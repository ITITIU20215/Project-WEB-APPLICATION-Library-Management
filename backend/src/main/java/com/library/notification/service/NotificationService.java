package com.library.notification.service;

import com.library.common.ApiException;
import com.library.common.LibraryTime;
import com.library.common.PageResponse;
import com.library.notification.dto.NotificationResponse;
import com.library.notification.dto.UnreadCountResponse;
import com.library.notification.entity.Notification;
import com.library.notification.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final LibraryTime libraryTime;

    @Transactional(readOnly = true)
    public UnreadCountResponse unreadCount(Long userId) {
        return new UnreadCountResponse(notificationRepository.countByUserIdAndReadAtIsNull(userId));
    }

    @Transactional(readOnly = true)
    public PageResponse<NotificationResponse> myNotifications(
            Long userId, boolean unreadOnly, Pageable pageable) {
        Page<NotificationResponse> page =
                notificationRepository
                        .findForUser(userId, unreadOnly, pageable)
                        .map(NotificationResponse::from);
        return PageResponse.from(page);
    }

    @Transactional
    public NotificationResponse markRead(Long notificationId, Long userId) {
        Notification notification =
                notificationRepository
                        .findById(notificationId)
                        .orElseThrow(
                                () ->
                                        ApiException.notFound(
                                                "NOTIFICATION_NOT_FOUND",
                                                "Notification not found"));
        if (!notification.getUser().getId().equals(userId)) {
            throw ApiException.forbidden("NOT_OWNER", "Not your notification");
        }
        if (notification.getReadAt() == null) {
            notification.setReadAt(libraryTime.now());
            notification = notificationRepository.save(notification);
        }
        return NotificationResponse.from(notification);
    }

    @Transactional
    public void markAllRead(Long userId) {
        notificationRepository.markAllRead(userId, libraryTime.now());
    }
}
