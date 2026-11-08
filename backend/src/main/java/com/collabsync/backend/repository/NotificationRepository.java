package com.collabsync.backend.repository;

import com.collabsync.backend.domain.model.Notification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    Page<Notification> findByRecipientId(Long recipientId, Pageable pageable);

    Page<Notification> findByRecipientIdAndReadAtIsNull(Long recipientId, Pageable pageable);

    long countByRecipientIdAndReadAtIsNull(Long recipientId);

    Optional<Notification> findByIdAndRecipientId(Long id, Long recipientId);

    @Modifying
    @Query("update Notification n set n.readAt = :now where n.recipientId = :recipientId and n.readAt is null")
    int markAllRead(Long recipientId, Instant now);

    /**
     * Idempotent insert: Kafka delivers at least once, so the same event can arrive twice.
     * The unique (event_id, recipient_id) constraint turns the duplicate into a no-op.
     */
    @Modifying
    @Query(value = """
            insert into notifications (recipient_id, event_id, type, project_id, task_id, actor_username, message)
            values (:recipientId, :eventId, :type, :projectId, :taskId, :actorUsername, :message)
            on conflict (event_id, recipient_id) do nothing
            """, nativeQuery = true)
    int insertIfAbsent(Long recipientId, UUID eventId, String type, Long projectId, Long taskId,
                       String actorUsername, String message);
}
