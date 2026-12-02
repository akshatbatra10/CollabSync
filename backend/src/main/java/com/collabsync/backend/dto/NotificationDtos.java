package com.collabsync.backend.dto;

import com.collabsync.backend.domain.enums.EventType;
import com.collabsync.backend.domain.model.Notification;

import java.time.Instant;

public final class NotificationDtos {

    private NotificationDtos() {
    }

    public record NotificationResponse(Long id, EventType type, String message, Long projectId, Long taskId,
                                       String actorUsername, boolean read, Instant createdAt) {
        public static NotificationResponse from(Notification n) {
            return new NotificationResponse(n.getId(), n.getType(), n.getMessage(), n.getProjectId(),
                    n.getTaskId(), n.getActorUsername(), n.isRead(), n.getCreatedAt());
        }
    }

    public record UnreadCountResponse(long unread) {
    }
}
