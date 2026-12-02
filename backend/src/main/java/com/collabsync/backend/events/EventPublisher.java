package com.collabsync.backend.events;

import com.collabsync.backend.domain.enums.EventType;
import com.collabsync.backend.domain.model.OutboxEvent;
import com.collabsync.backend.repository.OutboxEventRepository;
import com.collabsync.backend.security.AuthUser;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * Records a domain event in the outbox table. MANDATORY propagation enforces that it joins the
 * caller's transaction: the event commits if and only if the business change commits.
 */
@Component
@RequiredArgsConstructor
public class EventPublisher {

    private final OutboxEventRepository outboxRepository;
    private final ObjectMapper objectMapper;
    private final Clock clock;
    private final ApplicationEventPublisher applicationEvents;

    @Transactional(propagation = Propagation.MANDATORY)
    public DomainEvent publish(EventType type, Long projectId, Long taskId, AuthUser actor,
                               Collection<Long> recipients, String message, Map<String, Object> data) {
        List<Long> recipientIds = recipients.stream()
                .filter(Objects::nonNull)
                .filter(id -> !id.equals(actor.id()))
                .distinct()
                .toList();
        DomainEvent event = new DomainEvent(UUID.randomUUID(), type, projectId, taskId,
                new DomainEvent.Actor(actor.id(), actor.username()), recipientIds, message, data, clock.instant());
        try {
            outboxRepository.save(new OutboxEvent(event.eventId(), taskId != null ? "TASK" : "PROJECT",
                    taskId != null ? taskId : projectId, type.name(), String.valueOf(projectId),
                    objectMapper.writeValueAsString(event), event.occurredAt()));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Could not serialize event " + type, e);
        }
        // Lets the relay publish right after commit instead of waiting for its next poll.
        applicationEvents.publishEvent(new OutboxWritten());
        return event;
    }
}
