// Package events defines the event envelope published by the core API's transactional outbox.
package events

import (
	"encoding/json"
	"time"
)

// Event mirrors com.collabsync.backend.events.DomainEvent. Field names are a cross-service contract.
type Event struct {
	EventID      string         `json:"eventId"`
	Type         string         `json:"type"`
	ProjectID    int64          `json:"projectId"`
	TaskID       *int64         `json:"taskId,omitempty"`
	Actor        Actor          `json:"actor"`
	RecipientIDs []int64        `json:"recipientIds"`
	Message      string         `json:"message"`
	Data         map[string]any `json:"data"`
	OccurredAt   time.Time      `json:"occurredAt"`
}

type Actor struct {
	ID       int64  `json:"id"`
	Username string `json:"username"`
}

const (
	MemberRemoved  = "MEMBER_REMOVED"
	ProjectDeleted = "PROJECT_DELETED"
)

// UserIDFromData returns data.userId for membership events (JSON numbers decode as float64).
func (e Event) UserIDFromData() (int64, bool) {
	v, ok := e.Data["userId"].(float64)
	return int64(v), ok
}

func Decode(b []byte) (Event, error) {
	var e Event
	err := json.Unmarshal(b, &e)
	return e, err
}
