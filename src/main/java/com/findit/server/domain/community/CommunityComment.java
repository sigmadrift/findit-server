package com.findit.server.domain.community;

import com.findit.server.domain.user.Viewer;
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

    /** 비밀 댓글. 내용은 댓글 작성자, 글 작성자, 관리자만 읽는다. */
    @Column(name = "secret", nullable = false)
    private boolean secret;

    /** 신고로 숨긴 시각. 신고 처리(CommunityReportRepository)만 바꾼다. 작성자의 동시 수정이 숨김을 덮어쓰지 않게 여기서는 읽기만 한다. */
    @Column(name = "hidden_at", insertable = false, updatable = false)
    private LocalDateTime hiddenAt;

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
                            String authorId, String authorNickname, boolean secret) {
        this.id = id;
        this.postId = postId;
        this.content = content;
        this.authorId = authorId;
        this.authorNickname = authorNickname;
        this.secret = secret;
    }

    public static CommunityComment create(String postId, String content,
                                          String authorId, String authorNickname,
                                          boolean secret) {
        if (postId == null || postId.isBlank()) {
            throw new IllegalArgumentException("게시글 ID는 필수입니다.");
        }
        if (content == null || content.isBlank()) {
            throw new IllegalArgumentException("댓글 내용은 비어 있을 수 없습니다.");
        }
        return new CommunityComment(UUID.randomUUID().toString(), postId, content.trim(),
            authorId, authorNickname, secret);
    }

    public boolean isAuthor(String userId) {
        return authorId != null && authorId.equals(userId);
    }

    public boolean isHidden() {
        return hiddenAt != null;
    }

    /** 숨겨진 댓글은 작성자와 관리자에게만 보인다. */
    public boolean isVisibleTo(Viewer viewer) {
        return !isHidden() || viewer.admin() || isAuthor(viewer.userId());
    }

    public boolean isSecret() {
        return secret;
    }

    /** 내용을 읽을 수 있는지. post 는 이 댓글이 달린 글이다. */
    public boolean isReadableBy(Viewer viewer, CommunityPost post) {
        return !secret || viewer.admin() || isAuthor(viewer.userId()) || post.isAuthor(viewer.userId());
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
