// Package consumer reads the core API's event topic and hands each event to the hub.
package consumer

import (
	"context"
	"errors"
	"log/slog"
	"time"

	"github.com/akshatbatra10/collabsync/realtime-gateway/internal/events"
	"github.com/prometheus/client_golang/prometheus"
	"github.com/segmentio/kafka-go"
)

type Dispatcher interface {
	Dispatch(events.Event)
}

type Consumer struct {
	reader   *kafka.Reader
	dispatch Dispatcher
	log      *slog.Logger
	invalid  prometheus.Counter
}

// New starts from the latest offset: live updates only matter from now on, and anything older
// is already reflected in the data the browser loads over REST.
func New(brokers []string, topic, groupID string, d Dispatcher, reg prometheus.Registerer,
	log *slog.Logger) *Consumer {
	invalid := prometheus.NewCounter(prometheus.CounterOpts{
		Name: "gateway_invalid_events_total", Help: "Kafka messages that could not be decoded."})
	reg.MustRegister(invalid)
	return &Consumer{
		reader: kafka.NewReader(kafka.ReaderConfig{
			Brokers:        brokers,
			Topic:          topic,
			GroupID:        groupID,
			StartOffset:    kafka.LastOffset,
			MinBytes:       1,
			MaxBytes:       10 << 20,
			MaxWait:        500 * time.Millisecond,
			CommitInterval: time.Second,
		}),
		dispatch: d,
		log:      log,
		invalid:  invalid,
	}
}

// Run blocks until ctx is cancelled. Undecodable messages are counted and skipped; a push
// notification is best effort, so one bad record must not stop the stream.
func (c *Consumer) Run(ctx context.Context) error {
	defer c.reader.Close()
	for {
		msg, err := c.reader.ReadMessage(ctx)
		if err != nil {
			if errors.Is(err, context.Canceled) || ctx.Err() != nil {
				return nil
			}
			c.log.Error("kafka read failed", "err", err)
			select {
			case <-time.After(time.Second):
				continue
			case <-ctx.Done():
				return nil
			}
		}
		e, err := events.Decode(msg.Value)
		if err != nil {
			c.invalid.Inc()
			c.log.Warn("skipping undecodable event", "offset", msg.Offset, "partition", msg.Partition, "err", err)
			continue
		}
		c.dispatch.Dispatch(e)
	}
}
