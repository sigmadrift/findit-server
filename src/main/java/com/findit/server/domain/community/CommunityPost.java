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
 * 커뮤니티 게시글 애그리게이트 루트.
 */
@Entity
@Table(name = "community")
@Access(AccessType.FIELD)
public class CommunityPost {

    @Id
    @Column(name = "id", nullable = false, length = 36)
    private String id;

    @Column(name = "title", nullable = false, length = 255)
    private String title;

    @Column(name = "content", nullable = false, columnDefinition = "TEXT")
    private String content;

    @Column(name = "tag", length = 255)
    private String tag;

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

    protected CommunityPost() {
        // for JPA
    }

    private CommunityPost(String id, String title, String content, String tag,
                          String authorId, String authorNickname) {
        this.id = id;
        this.title = title;
        this.content = content;
        this.tag = tag;
        this.authorId = authorId;
        this.authorNickname = authorNickname;
    }

    public static CommunityPost create(String title, String content, String tag,
                                       String authorId, String authorNickname) {
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("제목은 비어 있을 수 없습니다.");
        }
        if (content == null || content.isBlank()) {
            throw new IllegalArgumentException("내용은 비어 있을 수 없습니다.");
        }
        return new CommunityPost(UUID.randomUUID().toString(), title.trim(), content,
            normalizeOptional(tag), authorId, authorNickname);
    }

    /** 제목/내용/태그 수정. 작성자·생성시각은 유지(updatedAt 은 JPA 가 갱신). */
    public void update(String title, String content, String tag) {
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("제목은 비어 있을 수 없습니다.");
        }
        if (content == null || content.isBlank()) {
            throw new IllegalArgumentException("내용은 비어 있을 수 없습니다.");
        }
        this.title = title.trim();
        this.content = content;
        this.tag = normalizeOptional(tag);
    }

    /** 주어진 사용자가 이 글의 작성자인지. */
    public boolean isAuthor(String userId) {
        return authorId != null && authorId.equals(userId);
    }

    public String getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getContent() {
        return content;
    }

    public String getTag() {
        return tag;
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

    private static String normalizeOptional(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
