package com.findit.server.application.community.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "좋아요 상태")
public record LikeResponse(
    @Schema(description = "내가 누른 상태") boolean liked,
    @Schema(description = "총 좋아요 수") long likeCount
) {
}
