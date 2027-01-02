package com.findit.server.application.community.dto;

import com.findit.server.domain.community.CommunityComment;
import com.findit.server.domain.community.CommunityPost;
import com.findit.server.domain.user.Viewer;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;

@Schema(description = "커뮤니티 댓글")
public record CommentResponse(
    @Schema(description = "댓글 ID(UUID)") String id,
    @Schema(description = "게시글 ID") String postId,
    @Schema(description = "답글이 붙은 뿌리 댓글 ID. 뿌리 댓글이면 null") String parentId,
    @Schema(description = "답을 받는 사람의 닉네임. 뿌리 댓글이거나 받는 사람이 탈퇴했으면 null") String replyToNickname,
    @Schema(description = "내용. 읽을 수 없는 비밀 댓글이면 null") String content,
    @Schema(description = "작성자 ID") String authorId,
    @Schema(description = "작성자 닉네임") String authorNickname,
    @Schema(description = "비밀 댓글인지") boolean secret,
    @Schema(description = "내용을 읽을 수 있는지") boolean readable,
    @Schema(description = "신고로 숨겨졌는지. 숨겨진 댓글은 작성자와 관리자만 받는다") boolean hidden,
    @Schema(description = "작성 시각") LocalDateTime createdAt,
    @Schema(description = "수정 시각") LocalDateTime updatedAt
) {

    /** viewer 에게 줄 댓글. post 는 댓글이 달린 글이다. */
    public static CommentResponse of(CommunityComment comment, CommunityPost post, Viewer viewer) {
        boolean readable = comment.isReadableBy(viewer, post);
        return new CommentResponse(
            comment.getId(),
            comment.getPostId(),
            comment.getParent() == null ? null : comment.getParent().getId(),
            comment.getReplyToNickname(),
            readable ? comment.getContent() : null,
            comment.getAuthorId(),
            comment.getAuthorNickname(),
            comment.isSecret(),
            readable,
            comment.isHidden(),
            comment.getCreatedAt(),
            comment.getUpdatedAt()
        );
    }
}
