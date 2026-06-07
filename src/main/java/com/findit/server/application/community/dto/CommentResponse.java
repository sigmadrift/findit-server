package com.findit.server.application.community.dto;

import com.findit.server.domain.community.CommunityComment;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;

@Schema(description = "커뮤니티 댓글")
public record CommentResponse(
    @Schema(description = "댓글 ID(UUID)") String id,
    @Schema(description = "게시글 ID") String postId,
    @Schema(description = "내용") String content,
    @Schema(description = "작성자 ID") String authorId,
    @Schema(description = "작성자 닉네임") String authorNickname,
    @Schema(description = "작성 시각") LocalDateTime createdAt,
    @Schema(description = "수정 시각") LocalDateTime updatedAt
) {

    public static CommentResponse fromEntity(CommunityComment comment) {
        if (comment == null) {
            return null;
        }
        return new CommentResponse(
            comment.getId(),
            comment.getPostId(),
            comment.getContent(),
            comment.getAuthorId(),
            comment.getAuthorNickname(),
            comment.getCreatedAt(),
            comment.getUpdatedAt()
        );
    }
}
