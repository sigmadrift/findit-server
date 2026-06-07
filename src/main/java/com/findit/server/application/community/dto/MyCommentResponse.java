package com.findit.server.application.community.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;

@Schema(description = "내가 쓴 댓글(원문 제목 포함)")
public record MyCommentResponse(
    @Schema(description = "댓글 ID") String id,
    @Schema(description = "원문 게시글 ID") String postId,
    @Schema(description = "원문 게시글 제목") String postTitle,
    @Schema(description = "댓글 내용") String content,
    @Schema(description = "작성 시각") LocalDateTime createdAt
) {
}
