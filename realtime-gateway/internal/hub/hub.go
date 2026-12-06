// Package hub routes events to WebSocket connections: board events to everyone viewing a
// project, notification events to their recipients on any page.
package hub

import (
	"encoding/json"
	"log/slog"
	"sync"

	"github.com/akshatbatra10/collabsync/realtime-gateway/internal/events"
	"github.com/prometheus/client_golang/prometheus"
)

// Frame is the JSON message sent to browsers.
type Frame struct {
	Type      string        `json:"type"` // "event" | "notification" | "subscribed" | "unsubscribed" | "error"
	ProjectID int64         `json:"projectId,omitempty"`
	Event     *events.Event `json:"event,omitempty"`
	Message   string        `json:"message,omitempty"`
}

// Subscriber is one connection. Send must never block; a full buffer means the client is too
// slow and the hub disconnects it rather than stalling every other client.
type Subscriber struct {
	UserID int64
	send   chan []byte
	once   sync.Once
	done   chan struct{}
}

func NewSubscriber(userID int64, buffer int) *Subscriber {
	return &Subscriber{UserID: userID, send: make(chan []byte, buffer), done: make(chan struct{})}
}

// Outbox yields frames to write to the socket.
func (s *Subscriber) Outbox() <-chan []byte { return s.send }

// Done is closed when the hub drops the subscriber (slow consumer or shutdown).
func (s *Subscriber) Done() <-chan struct{} { return s.done }

// Deliver queues a direct reply. It drops the frame if the buffer is full.
func (s *Subscriber) Deliver(msg []byte) bool { return trySend(s, msg) }

func (s *Subscriber) close() { s.once.Do(func() { close(s.done) }) }

type Metrics struct {
	Connections prometheus.Gauge
	Dispatched  *prometheus.CounterVec
	Dropped     prometheus.Counter
}

func NewMetrics(reg prometheus.Registerer) *Metrics {
	m := &Metrics{
		Connections: prometheus.NewGauge(prometheus.GaugeOpts{
			Name: "gateway_connections", Help: "Open WebSocket connections."}),
		Dispatched: prometheus.NewCounterVec(prometheus.CounterOpts{
			Name: "gateway_events_dispatched_total", Help: "Events routed to clients, by type."}, []string{"type"}),
		Dropped: prometheus.NewCounter(prometheus.CounterOpts{
			Name: "gateway_slow_clients_dropped_total", Help: "Clients disconnected for not keeping up."}),
	}
	reg.MustRegister(m.Connections, m.Dispatched, m.Dropped)
	return m
}

type Hub struct {
	mu        sync.RWMutex
	byUser    map[int64]map[*Subscriber]struct{}
	byProject map[int64]map[*Subscriber]struct{}
	metrics   *Metrics
	log       *slog.Logger
}

func New(metrics *Metrics, log *slog.Logger) *Hub {
	return &Hub{
		byUser:    make(map[int64]map[*Subscriber]struct{}),
		byProject: make(map[int64]map[*Subscriber]struct{}),
		metrics:   metrics,
		log:       log,
	}
}

func (h *Hub) Register(s *Subscriber) {
	h.mu.Lock()
	defer h.mu.Unlock()
	add(h.byUser, s.UserID, s)
	h.metrics.Connections.Inc()
}

func (h *Hub) Unregister(s *Subscriber) {
	h.mu.Lock()
	defer h.mu.Unlock()
	if _, ok := h.byUser[s.UserID][s]; !ok {
		return
	}
	remove(h.byUser, s.UserID, s)
	for pid, subs := range h.byProject {
		if _, ok := subs[s]; ok {
			remove(h.byProject, pid, s)
		}
	}
	h.metrics.Connections.Dec()
	s.close()
}

func (h *Hub) Subscribe(s *Subscriber, projectID int64) {
	h.mu.Lock()
	defer h.mu.Unlock()
	add(h.byProject, projectID, s)
}

func (h *Hub) Unsubscribe(s *Subscriber, projectID int64) {
	h.mu.Lock()
	defer h.mu.Unlock()
	remove(h.byProject, projectID, s)
}

// Dispatch fans an event out. Board viewers get it as "event"; recipients get "notification".
func (h *Hub) Dispatch(e events.Event) {
	board, _ := json.Marshal(Frame{Type: "event", ProjectID: e.ProjectID, Event: &e})
	notice, _ := json.Marshal(Frame{Type: "notification", ProjectID: e.ProjectID, Event: &e})

	h.mu.RLock()
	var slow []*Subscriber
	for s := range h.byProject[e.ProjectID] {
		if !trySend(s, board) {
			slow = append(slow, s)
		}
	}
	for _, uid := range e.RecipientIDs {
		for s := range h.byUser[uid] {
			if !trySend(s, notice) {
				slow = append(slow, s)
			}
		}
	}
	h.mu.RUnlock()

	h.metrics.Dispatched.WithLabelValues(e.Type).Inc()
	for _, s := range slow {
		h.log.Warn("dropping slow client", "user", s.UserID)
		h.metrics.Dropped.Inc()
		h.Unregister(s)
	}
	h.applyMembershipChange(e)
}

// Access is cached for a short TTL, so a removed member is also evicted from the board room
// immediately when the removal event arrives.
func (h *Hub) applyMembershipChange(e events.Event) {
	switch e.Type {
	case events.MemberRemoved:
		uid, ok := e.UserIDFromData()
		if !ok {
			return
		}
		h.mu.Lock()
		for s := range h.byProject[e.ProjectID] {
			if s.UserID == uid {
				remove(h.byProject, e.ProjectID, s)
			}
		}
		h.mu.Unlock()
	case events.ProjectDeleted:
		h.mu.Lock()
		delete(h.byProject, e.ProjectID)
		h.mu.Unlock()
	}
}

// Stats returns connection and room counts (for tests and debugging).
func (h *Hub) Stats() (users, projects int) {
	h.mu.RLock()
	defer h.mu.RUnlock()
	return len(h.byUser), len(h.byProject)
}

func trySend(s *Subscriber, msg []byte) bool {
	select {
	case s.send <- msg:
		return true
	default:
		return false
	}
}

func add(m map[int64]map[*Subscriber]struct{}, key int64, s *Subscriber) {
	if m[key] == nil {
		m[key] = make(map[*Subscriber]struct{})
	}
	m[key][s] = struct{}{}
}

func remove(m map[int64]map[*Subscriber]struct{}, key int64, s *Subscriber) {
	delete(m[key], s)
	if len(m[key]) == 0 {
		delete(m, key)
	}
}
