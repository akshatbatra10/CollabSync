package com.collabsync.backend.events;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.collabsync.backend.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Builds each user's notification inbox from the event stream. Exceptions propagate to the
 * Kafka error handler, which retries and finally routes the record to the dead-letter topic.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationProjector {

    private final ObjectMapper objectMapper;
    private final NotificationRepository notificationRepository;

    @KafkaListener(topics = "${app.kafka.events-topic}", groupId = "core-api-notifications")
    @Transactional
    public void onMessage(String message) throws Exception {
        project(objectMapper.readValue(message, DomainEvent.class));
    }

    @Transactional
    public int project(DomainEvent event) {
        int created = 0;
        for (Long recipientId : event.recipientIds()) {
            created += notificationRepository.insertIfAbsent(recipientId, event.eventId(), event.type().name(),
                    event.projectId(), event.taskId(), event.actor().username(), event.message());
        }
        if (created > 0) {
            log.debug("Created {} notifications for {} {}", created, event.type(), event.eventId());
        }
        return created;
    }
}
