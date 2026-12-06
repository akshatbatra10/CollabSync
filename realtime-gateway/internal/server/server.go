// Package server exposes the WebSocket endpoint plus health and metrics endpoints.
package server

import (
	"context"
	"encoding/json"
	"log/slog"
	"net/http"
	"slices"
	"sync/atomic"
	"time"

	"github.com/akshatbatra10/collabsync/realtime-gateway/internal/access"
	"github.com/akshatbatra10/collabsync/realtime-gateway/internal/auth"
	"github.com/akshatbatra10/collabsync/realtime-gateway/internal/hub"
	"github.com/gorilla/websocket"
	"github.com/prometheus/client_golang/prometheus"
	"github.com/prometheus/client_golang/prometheus/promhttp"
)

const (
	writeTimeout   = 10 * time.Second
	pongTimeout    = 60 * time.Second
	pingInterval   = 25 * time.Second
	maxMessageSize = 4 << 10
	sendBuffer     = 64
)

// clientMessage is what browsers send: {"action":"subscribe","projectId":12}.
type clientMessage struct {
	Action    string `json:"action"`
	ProjectID int64  `json:"projectId"`
}

type Server struct {
	hub      *hub.Hub
	verifier *auth.Verifier
	access   access.Checker
	upgrader websocket.Upgrader
	ready    *atomic.Bool
	log      *slog.Logger
}

func New(h *hub.Hub, v *auth.Verifier, a access.Checker, allowedOrigins []string, ready *atomic.Bool,
	log *slog.Logger) *Server {
	return &Server{
		hub:      h,
		verifier: v,
		access:   a,
		ready:    ready,
		log:      log,
		upgrader: websocket.Upgrader{
			ReadBufferSize:  1024,
			WriteBufferSize: 1024,
			CheckOrigin: func(r *http.Request) bool {
				origin := r.Header.Get("Origin")
				return origin == "" || slices.Contains(allowedOrigins, origin)
			},
		},
	}
}

func (s *Server) Routes(reg prometheus.Gatherer) http.Handler {
	mux := http.NewServeMux()
	mux.HandleFunc("GET /ws", s.handleWS)
	mux.HandleFunc("GET /healthz", func(w http.ResponseWriter, _ *http.Request) { w.WriteHeader(http.StatusOK) })
	mux.HandleFunc("GET /readyz", func(w http.ResponseWriter, _ *http.Request) {
		if !s.ready.Load() {
			w.WriteHeader(http.StatusServiceUnavailable)
			return
		}
		w.WriteHeader(http.StatusOK)
	})
	mux.Handle("GET /metrics", promhttp.HandlerFor(reg, promhttp.HandlerOpts{}))
	return mux
}

// handleWS authenticates before upgrading. Browsers cannot set headers on WebSocket requests,
// so the access token travels in the query string (over TLS in production).
func (s *Server) handleWS(w http.ResponseWriter, r *http.Request) {
	token := r.URL.Query().Get("token")
	principal, err := s.verifier.Verify(token)
	if err != nil {
		http.Error(w, "unauthorized", http.StatusUnauthorized)
		return
	}
	conn, err := s.upgrader.Upgrade(w, r, nil)
	if err != nil {
		return // the upgrader already replied
	}

	sub := hub.NewSubscriber(principal.UserID, sendBuffer)
	s.hub.Register(sub)
	s.log.Info("client connected", "user", principal.UserID)

	ctx, cancel := context.WithCancel(r.Context())
	go s.writePump(ctx, conn, sub, principal.ExpiresAt)
	s.readPump(ctx, conn, sub, token)

	cancel()
	s.hub.Unregister(sub)
	conn.Close()
	s.log.Info("client disconnected", "user", principal.UserID)
}

func (s *Server) readPump(ctx context.Context, conn *websocket.Conn, sub *hub.Subscriber, token string) {
	conn.SetReadLimit(maxMessageSize)
	_ = conn.SetReadDeadline(time.Now().Add(pongTimeout))
	conn.SetPongHandler(func(string) error { return conn.SetReadDeadline(time.Now().Add(pongTimeout)) })

	for {
		var msg clientMessage
		if err := conn.ReadJSON(&msg); err != nil {
			return
		}
		switch msg.Action {
		case "subscribe":
			allowed, err := s.access.CanView(ctx, token, sub.UserID, msg.ProjectID)
			switch {
			case err != nil:
				s.log.Warn("access check failed", "user", sub.UserID, "project", msg.ProjectID, "err", err)
				s.reply(sub, hub.Frame{Type: "error", ProjectID: msg.ProjectID, Message: "try again later"})
			case !allowed:
				s.reply(sub, hub.Frame{Type: "error", ProjectID: msg.ProjectID, Message: "project not found"})
			default:
				s.hub.Subscribe(sub, msg.ProjectID)
				s.reply(sub, hub.Frame{Type: "subscribed", ProjectID: msg.ProjectID})
			}
		case "unsubscribe":
			s.hub.Unsubscribe(sub, msg.ProjectID)
			s.reply(sub, hub.Frame{Type: "unsubscribed", ProjectID: msg.ProjectID})
		default:
			s.reply(sub, hub.Frame{Type: "error", Message: "unknown action"})
		}
	}
}

// writePump is the only goroutine that writes to the socket (gorilla allows one writer).
// It also closes the connection when the access token expires.
func (s *Server) writePump(ctx context.Context, conn *websocket.Conn, sub *hub.Subscriber, expires time.Time) {
	ping := time.NewTicker(pingInterval)
	defer ping.Stop()
	expiry := time.NewTimer(time.Until(expires))
	defer expiry.Stop()

	closeWith := func(code int, reason string) {
		_ = conn.WriteControl(websocket.CloseMessage, websocket.FormatCloseMessage(code, reason),
			time.Now().Add(writeTimeout))
		conn.Close()
	}

	for {
		select {
		case msg := <-sub.Outbox():
			_ = conn.SetWriteDeadline(time.Now().Add(writeTimeout))
			if err := conn.WriteMessage(websocket.TextMessage, msg); err != nil {
				conn.Close()
				return
			}
		case <-ping.C:
			if err := conn.WriteControl(websocket.PingMessage, nil, time.Now().Add(writeTimeout)); err != nil {
				conn.Close()
				return
			}
		case <-expiry.C:
			closeWith(4001, "token expired")
			return
		case <-sub.Done():
			closeWith(websocket.ClosePolicyViolation, "too slow")
			return
		case <-ctx.Done():
			closeWith(websocket.CloseGoingAway, "server shutting down")
			return
		}
	}
}

func (s *Server) reply(sub *hub.Subscriber, f hub.Frame) {
	b, _ := json.Marshal(f)
	sub.Deliver(b)
}
