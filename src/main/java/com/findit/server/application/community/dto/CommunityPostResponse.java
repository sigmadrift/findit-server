package com.findit.server.application.community.dto;

import com.findit.server.domain.community.CommunityPost;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import java.util.List;

@Schema(description = "커뮤니티 게시글")
public record CommunityPostResponse(
    @Schema(description = "게시글 ID(UUID)") String id,
    @Schema(description = "제목") String title,
    @Schema(description = "내용") String content,
    @Schema(description = "태그") String tag,
    @Schema(description = "작성자 ID") String authorId,
    @Schema(description = "작성자 닉네임") String authorNickname,
    @Schema(description = "첨부 이미지 URL 목록") List<String> imageUrls,
    @Schema(description = "좋아요 수") long likeCount,
    @Schema(description = "내가 좋아요한 상태") boolean liked,
    @Schema(description = "신고로 숨겨졌는지. 숨겨진 글은 작성자와 관리자만 받는다") boolean hidden,
    @Schema(description = "작성 시각") LocalDateTime createdAt,
    @Schema(description = "수정 시각") LocalDateTime updatedAt
) {

    public static CommunityPostResponse fromEntity(CommunityPost post) {
        return fromEntity(post, 0L, false);
    }

    public static CommunityPostResponse fromEntity(CommunityPost post, long likeCount,
                                                   boolean liked) {
        if (post == null) {
            return null;
        }
        return new CommunityPostResponse(
            post.getId(),
            post.getTitle(),
            post.getContent(),
            post.getTag(),
            post.getAuthorId(),
            post.getAuthorNickname(),
            post.getImageUrls(),
            likeCount,
            liked,
            post.isHidden(),
            post.getCreatedAt(),
            post.getUpdatedAt()
        );
    }
}
