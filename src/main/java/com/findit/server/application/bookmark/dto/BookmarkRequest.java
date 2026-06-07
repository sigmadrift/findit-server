package com.findit.server.application.bookmark.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "북마크 추가 요청(아이템 스냅샷 포함)")
public record BookmarkRequest(
    @Schema(description = "아이템 ID(atcId)", required = true)
    @NotBlank(message = "아이템 ID는 필수입니다")
    @Size(max = 100)
    String itemId,

    @Schema(description = "아이템 종류 get|lost")
    @Size(max = 10)
    String itemType,

    @Schema(description = "물품명")
    @Size(max = 255)
    String name,

    @Schema(description = "장소")
    @Size(max = 255)
    String place,

    @Schema(description = "이미지 URL")
    String imageUrl,

    @Schema(description = "분류")
    @Size(max = 255)
    String category,

    @Schema(description = "일자")
    @Size(max = 20)
    String itemDate
) {
}
