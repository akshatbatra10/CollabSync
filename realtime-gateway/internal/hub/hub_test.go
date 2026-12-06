package hub

import (
	"encoding/json"
	"io"
	"log/slog"
	"testing"

	"github.com/akshatbatra10/collabsync/realtime-gateway/internal/events"
	"github.com/prometheus/client_golang/prometheus"
	"github.com/prometheus/client_golang/prometheus/testutil"
)

func newHub() *Hub {
	return New(NewMetrics(prometheus.NewRegistry()), slog.New(slog.NewTextHandler(io.Discard, nil)))
}

func next(t *testing.T, s *Subscriber) Frame {
	t.Helper()
	select {
	case b := <-s.Outbox():
		var f Frame
		if err := json.Unmarshal(b, &f); err != nil {
			t.Fatal(err)
		}
		return f
	default:
		t.Fatal("expected a frame, got none")
		return Frame{}
	}
}

func empty(t *testing.T, s *Subscriber) {
	t.Helper()
	select {
	case b := <-s.Outbox():
		t.Fatalf("expected no frame, got %s", b)
	default:
	}
}

func TestBoardEventsGoOnlyToProjectSubscribers(t *testing.T) {
	h := newHub()
	viewer, other := NewSubscriber(1, 4), NewSubscriber(2, 4)
	h.Register(viewer)
	h.Register(other)
	h.Subscribe(viewer, 10)
	h.Subscribe(other, 20)

	h.Dispatch(events.Event{Type: "TASK_MOVED", ProjectID: 10})

	if f := next(t, viewer); f.Type != "event" || f.Event.Type != "TASK_MOVED" {
		t.Fatalf("unexpected frame %+v", f)
	}
	empty(t, other)
}

func TestRecipientsGetNotificationsOnAnyPage(t *testing.T) {
	h := newHub()
	bobTab1, bobTab2 := NewSubscriber(2, 4), NewSubscriber(2, 4)
	h.Register(bobTab1)
	h.Register(bobTab2)

	h.Dispatch(events.Event{Type: "TASK_ASSIGNED", ProjectID: 10, RecipientIDs: []int64{2}})

	for _, tab := range []*Subscriber{bobTab1, bobTab2} {
		if f := next(t, tab); f.Type != "notification" {
			t.Fatalf("unexpected frame %+v", f)
		}
	}
}

func TestSlowClientIsDroppedWithoutBlockingOthers(t *testing.T) {
	h := newHub()
	slow, fast := NewSubscriber(1, 1), NewSubscriber(2, 8)
	h.Register(slow)
	h.Register(fast)
	h.Subscribe(slow, 10)
	h.Subscribe(fast, 10)

	h.Dispatch(events.Event{Type: "TASK_CREATED", ProjectID: 10})
	h.Dispatch(events.Event{Type: "TASK_CREATED", ProjectID: 10}) // slow's buffer is full now

	select {
	case <-slow.Done():
	default:
		t.Fatal("slow client should have been dropped")
	}
	next(t, fast)
	next(t, fast)
	if got := testutil.ToFloat64(h.metrics.Dropped); got != 1 {
		t.Fatalf("dropped = %v, want 1", got)
	}
	if got := testutil.ToFloat64(h.metrics.Connections); got != 1 {
		t.Fatalf("connections = %v, want 1", got)
	}
}

func TestRemovedMemberIsEvictedFromTheBoardRoom(t *testing.T) {
	h := newHub()
	bob := NewSubscriber(2, 4)
	h.Register(bob)
	h.Subscribe(bob, 10)

	h.Dispatch(events.Event{Type: events.MemberRemoved, ProjectID: 10, Data: map[string]any{"userId": float64(2)}})
	next(t, bob) // the removal itself is still delivered

	h.Dispatch(events.Event{Type: "TASK_CREATED", ProjectID: 10})
	empty(t, bob)
}

func TestUnregisterCleansUpRooms(t *testing.T) {
	h := newHub()
	s := NewSubscriber(1, 1)
	h.Register(s)
	h.Subscribe(s, 10)
	h.Unregister(s)
	h.Unregister(s) // idempotent

	if users, projects := h.Stats(); users != 0 || projects != 0 {
		t.Fatalf("stats = %d users, %d projects; want 0, 0", users, projects)
	}
}
