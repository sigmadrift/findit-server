package com.findit.server.application.bookmark.dto;

import com.findit.server.domain.bookmark.Bookmark;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;

@Schema(description = "북마크")
public record BookmarkResponse(
    @Schema(description = "북마크 ID") String id,
    @Schema(description = "아이템 ID(atcId)") String itemId,
    @Schema(description = "아이템 종류 get|lost") String itemType,
    @Schema(description = "물품명") String name,
    @Schema(description = "장소") String place,
    @Schema(description = "이미지 URL") String imageUrl,
    @Schema(description = "분류") String category,
    @Schema(description = "일자") String itemDate,
    @Schema(description = "북마크 시각") LocalDateTime createdAt
) {

    public static BookmarkResponse fromEntity(Bookmark b) {
        if (b == null) {
            return null;
        }
        return new BookmarkResponse(b.getId(), b.getItemId(), b.getItemType(), b.getName(),
            b.getPlace(), b.getImageUrl(), b.getCategory(), b.getItemDate(), b.getCreatedAt());
    }
}
