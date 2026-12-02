package com.collabsync.backend.events;

import com.collabsync.backend.domain.enums.EventType;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The single event envelope on the {@code collabsync.events} topic. Consumed by this service
 * (notifications) and by the Go realtime gateway (live board updates), so field names are a
 * cross-service contract.
 *
 * @param recipientIds users who should get a notification (never includes the actor)
 * @param message      human-readable summary, shown as the notification text
 * @param data         event-specific fields, e.g. the new task status
 */
public record DomainEvent(UUID eventId,
                          EventType type,
                          Long projectId,
                          Long taskId,
                          Actor actor,
                          List<Long> recipientIds,
                          String message,
                          Map<String, Object> data,
                          Instant occurredAt) {

    public record Actor(Long id, String username) {
    }
}
