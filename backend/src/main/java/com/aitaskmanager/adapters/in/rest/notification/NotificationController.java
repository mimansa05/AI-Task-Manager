package com.aitaskmanager.adapters.in.rest.notification;

import com.aitaskmanager.adapters.in.rest.auth.AuthController.MessageResponse;
import com.aitaskmanager.application.reminder.NotificationRepositoryPort.NotificationPage;
import com.aitaskmanager.application.reminder.NotificationRepositoryPort.NotificationView;
import com.aitaskmanager.application.reminder.ReminderScheduleService;
import com.aitaskmanager.bootstrap.security.CurrentUserProvider;
import com.aitaskmanager.domain.reminder.ReminderKind;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Owner-scoped REST endpoints for viewing and acknowledging in-app deadline notifications.
 */
@RestController
@RequestMapping("/api/v1/notifications")
public class NotificationController {

    private final ReminderScheduleService reminderScheduleService;
    private final CurrentUserProvider currentUserProvider;

    public NotificationController(
            ReminderScheduleService reminderScheduleService,
            CurrentUserProvider currentUserProvider) {
        this.reminderScheduleService = reminderScheduleService;
        this.currentUserProvider = currentUserProvider;
    }

    @GetMapping
    public ResponseEntity<NotificationPageResponse> listNotifications(
            @RequestParam(defaultValue = "false") boolean unreadOnly,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "30") int size) {
        UUID ownerId = currentUserProvider.requireUserId();
        NotificationPage result = reminderScheduleService.listNotifications(ownerId, unreadOnly, page, size);
        List<NotificationResponse> items = result.items().stream().map(this::toResponse).toList();
        return ResponseEntity.ok(new NotificationPageResponse(
                items, result.unreadCount(), result.page(), result.size(),
                result.totalElements(), result.totalPages()));
    }

    @PostMapping("/{notificationId}/read")
    @Transactional
    public ResponseEntity<NotificationResponse> markRead(@PathVariable UUID notificationId) {
        UUID ownerId = currentUserProvider.requireUserId();
        return ResponseEntity.ok(toResponse(reminderScheduleService.markRead(ownerId, notificationId)));
    }

    @PostMapping("/read-all")
    @Transactional
    public ResponseEntity<MessageResponse> markAllRead() {
        UUID ownerId = currentUserProvider.requireUserId();
        int updated = reminderScheduleService.markAllRead(ownerId);
        return ResponseEntity.ok(new MessageResponse("Marked " + updated + " notifications as read."));
    }

    private NotificationResponse toResponse(NotificationView view) {
        return new NotificationResponse(
                view.id(),
                view.taskId(),
                view.taskTitle(),
                view.kind(),
                view.scheduledAt(),
                view.createdAt(),
                view.readAt());
    }

    public record NotificationResponse(
            UUID id,
            UUID taskId,
            String taskTitle,
            ReminderKind kind,
            Instant scheduledAt,
            Instant createdAt,
            Instant readAt) {
    }

    public record NotificationPageResponse(
            List<NotificationResponse> items,
            long unreadCount,
            int page,
            int size,
            long totalElements,
            int totalPages) {
    }
}
