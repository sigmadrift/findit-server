package com.findit.server.domain.notification;

import jakarta.persistence.Access;
import jakarta.persistence.AccessType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.UUID;
import org.hibernate.annotations.CreationTimestamp;

/** 사용자 알림(키워드 매칭 등). */
@Entity
@Table(name = "notification")
@Access(AccessType.FIELD)
public class Notification {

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

    @Column(name = "is_read", nullable = false)
    private boolean read;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    protected Notification() {
        // for JPA
    }

    private Notification(String id, String userId, String type, String title, String message,
                         String itemId, String itemType, String keyword) {
        this.id = id;
        this.userId = userId;
        this.type = type;
        this.title = title;
        this.message = message;
        this.itemId = itemId;
        this.itemType = itemType;
        this.keyword = keyword;
        this.read = false;
    }

    public static Notification keywordMatch(String userId, String keyword, String title,
                                            String message, String itemId, String itemType) {
        return new Notification(UUID.randomUUID().toString(), userId, "keyword", title, message,
            itemId, itemType, keyword);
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
