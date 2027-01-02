package com.findit.server.domain.notification;

import com.findit.server.domain.community.CommunityComment;
import jakarta.persistence.Access;
import jakarta.persistence.AccessType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.UUID;
import org.hibernate.annotations.CreationTimestamp;

/** 사용자 알림. 키워드에 맞는 새 습득물이나, 내 글과 댓글에 달린 댓글을 알린다. */
@Entity
@Table(name = "notification")
@Access(AccessType.FIELD)
public class Notification {

    private static final int EXCERPT_LENGTH = 80;

    @Id
    @Column(name = "id", nullable = false, length = 36)
    private String id;

    @Column(name = "user_id", nullable = false, length = 36)
    private String userId;

    @Column(name = "type", nullable = false, length = 20)
    private String type;

    @Column(name = "title", nullable = false, length = 255)
    private String title;

    @Column(name = "message", length = 500)
    private String message;

    @Column(name = "item_id", length = 100)
    private String itemId;

    @Column(name = "item_type", length = 10)
    private String itemType;

    @Column(name = "keyword", length = 100)
    private String keyword;

    /** 알림을 만든 댓글. 댓글이 지워지면 DB 가 알림도 지운다. 키워드 알림이면 null 이다. */
    @Column(name = "comment_id", length = 36, updatable = false)
    private String commentId;

    @Column(name = "is_read", nullable = false)
    private boolean read;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    protected Notification() {
        // for JPA
    }

    private Notification(String id, String userId, String type, String title, String message,
                         String itemId, String itemType, String keyword, String commentId) {
        this.id = id;
        this.userId = userId;
        this.type = type;
        this.title = title;
        this.message = message;
        this.itemId = itemId;
        this.itemType = itemType;
        this.keyword = keyword;
        this.commentId = commentId;
        this.read = false;
    }

    public static Notification keywordMatch(String userId, String keyword, String title,
                                            String message, String itemId, String itemType) {
        return new Notification(UUID.randomUUID().toString(), userId, "keyword", title, message,
            itemId, itemType, keyword, null);
    }

    /** 글 작성자에게, 글에 댓글이 달렸다고 알린다. */
    public static Notification comment(String userId, CommunityComment comment) {
        return about(comment, userId, "COMMENT", "내 글에 새 댓글");
    }

    /** 댓글 작성자에게, 그 댓글에 답글이 달렸다고 알린다. */
    public static Notification reply(String userId, CommunityComment reply) {
        return about(reply, userId, "REPLY", "내 댓글에 새 답글");
    }

    private static Notification about(CommunityComment comment, String userId, String type, String title) {
        String message = comment.isSecret() ? (comment.getParent() == null ? "비밀 댓글이 달렸어요" : "비밀 답글이 달렸어요") : excerpt(comment.getContent());
        return new Notification(UUID.randomUUID().toString(), userId, type, title, message,
            comment.getPostId(), "POST", null, comment.getId());
    }

    private static String excerpt(String content) {
        return content.codePointCount(0, content.length()) <= EXCERPT_LENGTH
            ? content : content.substring(0, content.offsetByCodePoints(0, EXCERPT_LENGTH - 1)) + "…";
    }

    public void markRead() {
        this.read = true;
    }

    public boolean isOwnedBy(String userId) {
        return this.userId != null && this.userId.equals(userId);
    }

    public String getId() {
        return id;
    }

    public String getUserId() {
        return userId;
    }

    public String getType() {
        return type;
    }

    public String getTitle() {
        return title;
    }

    public String getMessage() {
        return message;
    }

    public String getItemId() {
        return itemId;
    }

    public String getItemType() {
        return itemType;
    }

    public String getKeyword() {
        return keyword;
    }

    public boolean isRead() {
        return read;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
