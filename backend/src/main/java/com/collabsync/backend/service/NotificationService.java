package com.collabsync.backend.service;

import com.collabsync.backend.dto.NotificationDtos.NotificationResponse;
import com.collabsync.backend.dto.NotificationDtos.UnreadCountResponse;
import com.collabsync.backend.dto.PageResponse;
import com.collabsync.backend.exception.NotFoundException;
import com.collabsync.backend.repository.NotificationRepository;
import com.collabsync.backend.security.AuthUser;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository repository;
    private final Clock clock;

    @Transactional(readOnly = true)
    public PageResponse<NotificationResponse> list(AuthUser me, boolean unreadOnly, Pageable pageable) {
        var page = unreadOnly
                ? repository.findByRecipientIdAndReadAtIsNull(me.id(), pageable)
                : repository.findByRecipientId(me.id(), pageable);
        return PageResponse.of(page, NotificationResponse::from);
    }

    @Transactional(readOnly = true)
    public UnreadCountResponse unreadCount(AuthUser me) {
        return new UnreadCountResponse(repository.countByRecipientIdAndReadAtIsNull(me.id()));
    }

    @Transactional
    public NotificationResponse markRead(AuthUser me, Long id) {
        var notification = repository.findByIdAndRecipientId(id, me.id())
                .orElseThrow(() -> new NotFoundException("Notification not found"));
        notification.markRead(clock.instant());
        return NotificationResponse.from(notification);
    }

    @Transactional
    public int markAllRead(AuthUser me) {
        return repository.markAllRead(me.id(), clock.instant());
    }
}
