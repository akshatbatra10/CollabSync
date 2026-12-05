package com.collabsync.backend.integration;

import com.collabsync.backend.domain.enums.EventType;
import com.collabsync.backend.events.DomainEvent;
import com.collabsync.backend.events.NotificationProjector;
import com.collabsync.backend.repository.NotificationRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class NotificationIdempotencyIntegrationTest extends IntegrationTest {

    @Autowired
    NotificationProjector projector;

    @Autowired
    NotificationRepository notifications;

    @Test
    void redeliveredEventDoesNotCreateDuplicateNotifications() throws Exception {
        TestUser actor = signup("actor");
        TestUser recipient = signup("recipient");
        DomainEvent event = new DomainEvent(UUID.randomUUID(), EventType.TASK_ASSIGNED, 1L, 2L,
                new DomainEvent.Actor(actor.id(), actor.username()), List.of(recipient.id()),
                "actor assigned you \"Task\"", Map.of(), Instant.now());

        assertThat(projector.project(event)).isEqualTo(1);
        assertThat(projector.project(event)).isZero();
        assertThat(notifications.countByRecipientIdAndReadAtIsNull(recipient.id())).isEqualTo(1);
    }
}
