package com.foodspot.notifications;

import com.foodspot.common.ApiResponse;
import com.foodspot.security.UserPrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    public ApiResponse<List<AppNotification>> myNotifications(@AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok("Notifications", notificationService.getForUser(principal.getUid()));
    }

    @PostMapping("/{id}/read")
    public ApiResponse<AppNotification> markRead(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ApiResponse.ok("Marked as read", notificationService.markRead(id, principal.getUid()));
    }
}
