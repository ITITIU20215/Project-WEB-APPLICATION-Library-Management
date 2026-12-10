package com.library.notification.controller;

import com.library.common.PageResponse;
import com.library.common.security.CurrentUser;
import com.library.notification.dto.NotificationResponse;
import com.library.notification.dto.UnreadCountResponse;
import com.library.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;

    @GetMapping("/me/notifications/unread-count")
    @PreAuthorize("isAuthenticated()")
    public UnreadCountResponse unreadCount(@AuthenticationPrincipal CurrentUser principal) {
        return notificationService.unreadCount(principal.id());
    }

    @GetMapping("/me/notifications")
    @PreAuthorize("isAuthenticated()")
    public PageResponse<NotificationResponse> myNotifications(
            @AuthenticationPrincipal CurrentUser principal,
            @RequestParam(defaultValue = "false") boolean unreadOnly,
            Pageable pageable) {
        return notificationService.myNotifications(principal.id(), unreadOnly, pageable);
    }

    @PatchMapping("/notifications/{id}/read")
    @PreAuthorize("isAuthenticated()")
    public NotificationResponse markRead(
            @AuthenticationPrincipal CurrentUser principal, @PathVariable Long id) {
        return notificationService.markRead(id, principal.id());
    }

    @PostMapping("/me/notifications/read-all")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("isAuthenticated()")
    public void markAllRead(@AuthenticationPrincipal CurrentUser principal) {
        notificationService.markAllRead(principal.id());
    }
}
