package com.findit.server.application.notification.dto;

import com.findit.server.domain.notification.Notification;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;

@Schema(description = "알림")
public record NotificationResponse(
    @Schema(description = "알림 ID") String id,
    @Schema(description = "유형 keyword|COMMENT|REPLY") String type,
    @Schema(description = "제목") String title,
    @Schema(description = "내용") String message,
    @Schema(description = "연관 아이템 ID. 습득물이면 atcId, 댓글 알림이면 글 ID") String itemId,
    @Schema(description = "아이템 종류 found|lost|POST") String itemType,
    @Schema(description = "매칭 키워드. 댓글 알림이면 null") String keyword,
    @Schema(description = "읽음 여부") boolean read,
    @Schema(description = "생성 시각") LocalDateTime createdAt
) {

    public static NotificationResponse fromEntity(Notification n) {
        return new NotificationResponse(n.getId(), n.getType(), n.getTitle(), n.getMessage(),
            n.getItemId(), n.getItemType(), n.getKeyword(), n.isRead(), n.getCreatedAt());
    }
}
