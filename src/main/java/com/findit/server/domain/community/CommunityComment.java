package com.findit.server.domain.community;

import jakarta.persistence.Access;
import jakarta.persistence.AccessType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.UUID;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

/**
 * 커뮤니티 댓글.
 */
@Entity
@Table(name = "community_comment")
@Access(AccessType.FIELD)
public class CommunityComment {

    @Id
    @Column(name = "id", nullable = false, length = 36)
    private String id;

    @Column(name = "post_id", nullable = false, length = 36)
    private String postId;

    @Column(name = "content", nullable = false, columnDefinition = "TEXT")
    private String content;

    @Column(name = "author_id", length = 36)
    private String authorId;

    @Column(name = "author_nickname", length = 100)
    private String authorNickname;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    protected CommunityComment() {
        // for JPA
    }

    private CommunityComment(String id, String postId, String content,
                            String authorId, String authorNickname) {
        this.id = id;
        this.postId = postId;
        this.content = content;
        this.authorId = authorId;
        this.authorNickname = authorNickname;
    }

    public static CommunityComment create(String postId, String content,
                                          String authorId, String authorNickname) {
        if (postId == null || postId.isBlank()) {
            throw new IllegalArgumentException("게시글 ID는 필수입니다.");
        }
        if (content == null || content.isBlank()) {
            throw new IllegalArgumentException("댓글 내용은 비어 있을 수 없습니다.");
        }
        return new CommunityComment(UUID.randomUUID().toString(), postId, content.trim(),
            authorId, authorNickname);
    }

    public boolean isAuthor(String userId) {
        return authorId != null && authorId.equals(userId);
    }

    public String getId() {
        return id;
    }

    public String getPostId() {
        return postId;
    }

    public String getContent() {
        return content;
    }

    public String getAuthorId() {
        return authorId;
    }

    public String getAuthorNickname() {
        return authorNickname;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}
