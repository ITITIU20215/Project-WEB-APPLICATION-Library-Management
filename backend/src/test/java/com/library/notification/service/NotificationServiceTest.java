package com.library.notification.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.library.common.ApiException;
import com.library.common.LibraryTime;
import com.library.notification.entity.Notification;
import com.library.notification.entity.NotificationType;
import com.library.notification.repository.NotificationRepository;
import com.library.user.entity.User;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock private NotificationRepository notificationRepository;
    @Mock private LibraryTime libraryTime;

    @InjectMocks private NotificationService service;

    @Test
    void markRead_rejectsOtherUser() {
        User owner = new User();
        ReflectionTestUtils.setField(owner, "id", 1L);

        Notification n = new Notification();
        ReflectionTestUtils.setField(n, "id", 10L);
        n.setUser(owner);
        n.setType(NotificationType.HOLD_READY);
        n.setMessage("Ready");

        when(notificationRepository.findById(10L)).thenReturn(Optional.of(n));

        assertThatThrownBy(() -> service.markRead(10L, 2L))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Not your notification");
    }

    @Test
    void markRead_setsReadAtForOwner() {
        User owner = new User();
        ReflectionTestUtils.setField(owner, "id", 1L);

        Notification n = new Notification();
        ReflectionTestUtils.setField(n, "id", 10L);
        n.setUser(owner);
        n.setType(NotificationType.DUE_SOON);
        n.setMessage("Due soon");

        LocalDateTime now = LocalDateTime.of(2026, 12, 11, 1, 0);
        when(notificationRepository.findById(10L)).thenReturn(Optional.of(n));
        when(libraryTime.now()).thenReturn(now);
        when(notificationRepository.save(n)).thenReturn(n);

        var res = service.markRead(10L, 1L);

        assertThat(res.readAt()).isEqualTo(now);
    }
}
