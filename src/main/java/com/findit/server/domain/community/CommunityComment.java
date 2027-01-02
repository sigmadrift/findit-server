package com.findit.server.domain.community;

import com.findit.server.domain.user.Viewer;
import com.findit.server.exception.InvalidRequestException;
import jakarta.persistence.Access;
import jakarta.persistence.AccessType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.UUID;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

/**
 * 커뮤니티 댓글. 글에 바로 달린 뿌리 댓글이거나, 뿌리 댓글에 달린 답글이다. 답글의 답글은 없다.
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

    /** 답글이 붙은 뿌리 댓글. 이 댓글이 뿌리면 null 이다. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_id", updatable = false)
    private CommunityComment parent;

    /** 답을 받는 사람. 답한 댓글의 작성자이며, 답글에 답했으면 뿌리 댓글 작성자가 아니라 그 답글의 작성자다. 뿌리 댓글이거나 받는 사람이 탈퇴했으면 null 이다. */
    @Column(name = "reply_to_author_id", length = 36, updatable = false)
    private String replyToAuthorId;

    /** 답한 댓글에 적혀 있던 작성자 닉네임. replyToAuthorId 와 함께 비운다. */
    @Column(name = "reply_to_nickname", length = 100, updatable = false)
    private String replyToNickname;

    @Column(name = "content", nullable = false, columnDefinition = "TEXT")
    private String content;

    @Column(name = "author_id", length = 36)
    private String authorId;

    @Column(name = "author_nickname", length = 100)
    private String authorNickname;

    /** 비밀 댓글. 내용은 댓글 작성자, 글 작성자, 관리자와, 답글이면 답을 받는 사람만 읽는다. */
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

    private CommunityComment(String id, String postId, CommunityComment replyTo, String content,
                            String authorId, String authorNickname, boolean secret) {
        this.id = id;
        this.postId = postId;
        if (replyTo != null) {
            this.parent = replyTo.getParent() == null ? replyTo : replyTo.getParent();
            this.replyToAuthorId = replyTo.getAuthorId();
            this.replyToNickname = replyTo.getAuthorId() == null ? null : replyTo.getAuthorNickname();
        }
        this.content = content;
        this.authorId = authorId;
        this.authorNickname = authorNickname;
        this.secret = secret;
    }

    /** replyTo 는 답할 댓글이고, 답글이 아니면 null 이다. 답글에 답하면 그 답글의 뿌리 댓글에 붙는다. */
    public static CommunityComment create(String postId, CommunityComment replyTo, String content,
                                          String authorId, String authorNickname,
                                          boolean secret) {
        if (postId == null || postId.isBlank()) {
            throw new IllegalArgumentException("게시글 ID는 필수입니다.");
        }
        if (content == null || content.isBlank()) {
            throw new IllegalArgumentException("댓글 내용은 비어 있을 수 없습니다.");
        }
        if (replyTo != null && !replyTo.getPostId().equals(postId)) {
            throw new InvalidRequestException("다른 글의 댓글에는 답할 수 없습니다.");
        }
        return new CommunityComment(UUID.randomUUID().toString(), postId, replyTo, content.trim(),
            authorId, authorNickname, secret);
    }

    public boolean isAuthor(String userId) {
        return authorId != null && authorId.equals(userId);
    }

    public boolean isHidden() {
        return hiddenAt != null;
    }

    /** 숨겨진 댓글은 작성자와 관리자에게만 보인다. 뿌리 댓글이 보이지 않으면 답글도 보이지 않는다. */
    public boolean isVisibleTo(Viewer viewer) {
        return (parent == null || parent.isVisibleTo(viewer))
            && (!isHidden() || viewer.admin() || isAuthor(viewer.userId()));
    }

    public boolean isSecret() {
        return secret;
    }

    /** 내용을 읽을 수 있는지. post 는 이 댓글이 달린 글이다. */
    public boolean isReadableBy(Viewer viewer, CommunityPost post) {
        return !secret || viewer.admin() || isAuthor(viewer.userId()) || post.isAuthor(viewer.userId())
            || (replyToAuthorId != null && replyToAuthorId.equals(viewer.userId()));
    }

    public String getId() {
        return id;
    }

    public String getPostId() {
        return postId;
    }

    public CommunityComment getParent() {
        return parent;
    }

    public String getReplyToAuthorId() {
        return replyToAuthorId;
    }

    public String getReplyToNickname() {
        return replyToNickname;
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
