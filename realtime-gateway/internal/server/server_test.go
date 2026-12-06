package server

import (
	"context"
	"io"
	"log/slog"
	"net/http/httptest"
	"strings"
	"sync/atomic"
	"testing"
	"time"

	"github.com/akshatbatra10/collabsync/realtime-gateway/internal/auth"
	"github.com/akshatbatra10/collabsync/realtime-gateway/internal/events"
	"github.com/akshatbatra10/collabsync/realtime-gateway/internal/hub"
	"github.com/golang-jwt/jwt/v5"
	"github.com/gorilla/websocket"
	"github.com/prometheus/client_golang/prometheus"
)

var secret = []byte("an-unguessable-test-secret-that-is-32b+")

type fakeAccess map[int64]bool

func (f fakeAccess) CanView(_ context.Context, _ string, _, projectID int64) (bool, error) {
	return f[projectID], nil
}

func token(t *testing.T, userID string) string {
	t.Helper()
	s, err := jwt.NewWithClaims(jwt.SigningMethodHS256, jwt.MapClaims{
		"iss": "collabsync", "sub": userID, "username": "u" + userID,
		"exp": time.Now().Add(time.Hour).Unix(),
	}).SignedString(secret)
	if err != nil {
		t.Fatal(err)
	}
	return s
}

func setup(t *testing.T) (*hub.Hub, string) {
	t.Helper()
	log := slog.New(slog.NewTextHandler(io.Discard, nil))
	reg := prometheus.NewRegistry()
	h := hub.New(hub.NewMetrics(reg), log)
	ready := &atomic.Bool{}
	ready.Store(true)
	srv := New(h, auth.NewVerifier(secret), fakeAccess{10: true}, nil, ready, log)
	ts := httptest.NewServer(srv.Routes(reg))
	t.Cleanup(ts.Close)
	return h, "ws" + strings.TrimPrefix(ts.URL, "http") + "/ws"
}

func dial(t *testing.T, url, tok string) *websocket.Conn {
	t.Helper()
	conn, _, err := websocket.DefaultDialer.Dial(url+"?token="+tok, nil)
	if err != nil {
		t.Fatal(err)
	}
	t.Cleanup(func() { conn.Close() })
	return conn
}

func read(t *testing.T, conn *websocket.Conn) hub.Frame {
	t.Helper()
	_ = conn.SetReadDeadline(time.Now().Add(2 * time.Second))
	var f hub.Frame
	if err := conn.ReadJSON(&f); err != nil {
		t.Fatal(err)
	}
	return f
}

func TestRejectsMissingOrInvalidToken(t *testing.T) {
	_, url := setup(t)
	_, resp, err := websocket.DefaultDialer.Dial(url+"?token=bad", nil)
	if err == nil || resp.StatusCode != 401 {
		t.Fatalf("expected 401, got err=%v resp=%v", err, resp)
	}
}

func TestSubscribeThenReceiveBoardEvents(t *testing.T) {
	h, url := setup(t)
	conn := dial(t, url, token(t, "7"))

	if err := conn.WriteJSON(clientMessage{Action: "subscribe", ProjectID: 10}); err != nil {
		t.Fatal(err)
	}
	if f := read(t, conn); f.Type != "subscribed" || f.ProjectID != 10 {
		t.Fatalf("unexpected frame %+v", f)
	}

	h.Dispatch(events.Event{Type: "TASK_MOVED", ProjectID: 10})
	if f := read(t, conn); f.Type != "event" || f.Event.Type != "TASK_MOVED" {
		t.Fatalf("unexpected frame %+v", f)
	}
}

func TestSubscribingToAForeignProjectIsRefused(t *testing.T) {
	h, url := setup(t)
	conn := dial(t, url, token(t, "7"))

	_ = conn.WriteJSON(clientMessage{Action: "subscribe", ProjectID: 99})
	if f := read(t, conn); f.Type != "error" {
		t.Fatalf("expected error frame, got %+v", f)
	}
	if _, projects := h.Stats(); projects != 0 {
		t.Fatalf("no room should exist, got %d", projects)
	}
}
