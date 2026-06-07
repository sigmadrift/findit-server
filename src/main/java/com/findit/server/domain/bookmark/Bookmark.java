package com.findit.server.domain.bookmark;

import jakarta.persistence.Access;
import jakarta.persistence.AccessType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.UUID;
import org.hibernate.annotations.CreationTimestamp;

/**
 * 사용자가 북마크한 분실/습득 아이템.
 * 아이템은 외부(경찰청) 데이터라 목록 표시에 필요한 스냅샷을 함께 저장한다.
 */
@Entity
@Table(name = "bookmark")
@Access(AccessType.FIELD)
public class Bookmark {

    @Id
    @Column(name = "id", nullable = false, length = 36)
    private String id;

    @Column(name = "user_id", nullable = false, length = 36)
    private String userId;

    @Column(name = "item_id", nullable = false, length = 100)
    private String itemId;

    @Column(name = "item_type", length = 10)
    private String itemType;

    @Column(name = "name", length = 255)
    private String name;

    @Column(name = "place", length = 255)
    private String place;

    @Column(name = "image_url", columnDefinition = "TEXT")
    private String imageUrl;

    @Column(name = "category", length = 255)
    private String category;

    @Column(name = "item_date", length = 20)
    private String itemDate;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    protected Bookmark() {
        // for JPA
    }

    private Bookmark(String id, String userId, String itemId, String itemType, String name,
                     String place, String imageUrl, String category, String itemDate) {
        this.id = id;
        this.userId = userId;
        this.itemId = itemId;
        this.itemType = itemType;
        this.name = name;
        this.place = place;
        this.imageUrl = imageUrl;
        this.category = category;
        this.itemDate = itemDate;
    }

    public static Bookmark create(String userId, String itemId, String itemType, String name,
                                  String place, String imageUrl, String category, String itemDate) {
        if (userId == null || userId.isBlank()) {
            throw new IllegalArgumentException("사용자 ID는 필수입니다.");
        }
        if (itemId == null || itemId.isBlank()) {
            throw new IllegalArgumentException("아이템 ID는 필수입니다.");
        }
        return new Bookmark(UUID.randomUUID().toString(), userId, itemId.trim(), itemType,
            name, place, imageUrl, category, itemDate);
    }

    public String getId() {
        return id;
    }

    public String getUserId() {
        return userId;
    }

    public String getItemId() {
        return itemId;
    }

    public String getItemType() {
        return itemType;
    }

    public String getName() {
        return name;
    }

    public String getPlace() {
        return place;
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public String getCategory() {
        return category;
    }

    public String getItemDate() {
        return itemDate;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
