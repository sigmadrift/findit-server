package com.findit.server.presentation.notification;

import com.findit.server.application.common.ApiResponse;
import com.findit.server.application.notification.NotificationApplicationService;
import com.findit.server.application.notification.dto.NotificationResponse;
import com.findit.server.exception.UnauthorizedException;
import io.micrometer.core.annotation.Timed;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
@Validated
@Tag(name = "Notification", description = "알림 API")
@Timed(value = "api.notifications", description = "Notification API timer")
public class NotificationController {

    private final NotificationApplicationService notificationService;

    @GetMapping
    @Operation(summary = "내 알림 목록", description = "최신순 알림을 조회합니다.")
    public ResponseEntity<ApiResponse<List<NotificationResponse>>> list(
            @AuthenticationPrincipal String userId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "30") @Min(1) @Max(100) int size) {
        requireLogin(userId);
        return ResponseEntity.ok(ApiResponse.success(notificationService.list(userId, page, size)));
    }

    @GetMapping("/unread-count")
    @Operation(summary = "안 읽은 알림 수")
    public ResponseEntity<ApiResponse<Map<String, Long>>> unreadCount(
            @AuthenticationPrincipal String userId) {
        requireLogin(userId);
        return ResponseEntity.ok(ApiResponse.success(
            Map.of("count", notificationService.unreadCount(userId))));
    }

    @PostMapping("/{id}/read")
    @Operation(summary = "알림 읽음 처리")
    public ResponseEntity<ApiResponse<Void>> markRead(
            @AuthenticationPrincipal String userId,
            @PathVariable String id) {
        requireLogin(userId);
        notificationService.markRead(userId, id);
        return ResponseEntity.ok(ApiResponse.success("읽음 처리", null));
    }

    @PostMapping("/read-all")
    @Operation(summary = "모든 알림 읽음 처리")
    public ResponseEntity<ApiResponse<Void>> markAllRead(
            @AuthenticationPrincipal String userId) {
        requireLogin(userId);
        notificationService.markAllRead(userId);
        return ResponseEntity.ok(ApiResponse.success("모두 읽음 처리", null));
    }

    private void requireLogin(String userId) {
        if (userId == null) {
            throw new UnauthorizedException("로그인이 필요합니다.");
        }
    }
}
