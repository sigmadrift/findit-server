package com.findit.server.domain.community;

import com.findit.server.domain.user.Viewer;
import jakarta.persistence.Access;
import jakarta.persistence.AccessType;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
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

    /** 탈퇴한 사용자의 글과 댓글에 남기는 작성자 이름. 이때 author_id 는 비어 있다. */
    public static final String WITHDRAWN_AUTHOR_NICKNAME = "탈퇴한 사용자";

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

    @Convert(converter = StringListConverter.class)
    @Column(name = "image_urls", columnDefinition = "TEXT")
    private List<String> imageUrls = new ArrayList<>();

    /** 신고로 숨긴 시각. 신고 처리(CommunityReportRepository)만 바꾼다. 작성자의 동시 수정이 숨김을 덮어쓰지 않게 여기서는 읽기만 한다. */
    @Column(name = "hidden_at", insertable = false, updatable = false)
    private LocalDateTime hiddenAt;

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
                          String authorId, String authorNickname, List<String> imageUrls) {
        this.id = id;
        this.title = title;
        this.content = content;
        this.tag = tag;
        this.authorId = authorId;
        this.authorNickname = authorNickname;
        this.imageUrls = normalizeImages(imageUrls);
    }

    public static CommunityPost create(String title, String content, String tag,
                                       String authorId, String authorNickname,
                                       List<String> imageUrls) {
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("제목은 비어 있을 수 없습니다.");
        }
        if (content == null || content.isBlank()) {
            throw new IllegalArgumentException("내용은 비어 있을 수 없습니다.");
        }
        return new CommunityPost(UUID.randomUUID().toString(), title.trim(), content,
            normalizeOptional(tag), authorId, authorNickname, imageUrls);
    }

    /** 제목/내용/태그/이미지 수정. 작성자·생성시각은 유지(updatedAt 은 JPA 가 갱신). */
    public void update(String title, String content, String tag, List<String> imageUrls) {
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("제목은 비어 있을 수 없습니다.");
        }
        if (content == null || content.isBlank()) {
            throw new IllegalArgumentException("내용은 비어 있을 수 없습니다.");
        }
        this.title = title.trim();
        this.content = content;
        this.tag = normalizeOptional(tag);
        this.imageUrls = normalizeImages(imageUrls);
    }

    private static List<String> normalizeImages(List<String> imageUrls) {
        if (imageUrls == null) {
            return new ArrayList<>();
        }
        return imageUrls.stream()
            .filter(Objects::nonNull)
            .flatMap(String::lines) // 줄바꿈으로 이어 저장하므로 줄바꿈이 든 값은 읽을 때 여러 주소가 된다.
            .filter(s -> !s.isBlank())
            .map(String::trim)
            .collect(java.util.stream.Collectors.toCollection(ArrayList::new));
    }

    /** 주어진 사용자가 이 글의 작성자인지. */
    public boolean isAuthor(String userId) {
        return authorId != null && authorId.equals(userId);
    }

    public boolean isHidden() {
        return hiddenAt != null;
    }

    /** 숨겨진 글은 작성자와 관리자에게만 보인다. */
    public boolean isVisibleTo(Viewer viewer) {
        return !isHidden() || viewer.admin() || isAuthor(viewer.userId());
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

    public List<String> getImageUrls() {
        return imageUrls == null ? new ArrayList<>() : imageUrls;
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
