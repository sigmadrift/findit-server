package com.findit.server.domain.profile;

import jakarta.persistence.Access;
import jakarta.persistence.AccessType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

/**
 * 사용자 프로필. PK는 연결된 {@code users.id}와 동일한 UUID 문자열이다.
 */
@Entity
@Table(name = "profiles")
@Access(AccessType.FIELD)
public class Profile {

    @Id
    @Column(name = "id", nullable = false, length = 36)
    private String id;

    @Column(name = "email", length = 255)
    private String email;

    @Column(name = "nickname", length = 100)
    private String nickname;

    /** 닉네임 비교용 값. {@link Nickname#key()} */
    @Column(name = "nickname_key", length = 100)
    private String nicknameKey;

    @Column(name = "state", length = 100)
    private String state;

    @Column(name = "city", length = 100)
    private String city;

    @Column(name = "keywords", columnDefinition = "TEXT")
    private String keywords;

    @Column(name = "avatar_url", length = 500)
    private String avatarUrl;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    protected Profile() {
        // for JPA
    }

    private Profile(String id, String email, Nickname nickname, String state, String city,
                    String keywords, String avatarUrl) {
        this.id = id;
        this.email = email;
        if (nickname != null) {
            setNickname(nickname);
        }
        this.state = state;
        this.city = city;
        this.keywords = keywords;
        this.avatarUrl = avatarUrl;
    }

    public static Profile create(String id, String email, Nickname nickname, String state,
                                 String city, String keywords, String avatarUrl) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("프로필 ID는 비어 있을 수 없습니다.");
        }
        return new Profile(id, email, nickname, state, city, keywords, avatarUrl);
    }

    /**
     * null 이 아닌 필드만 부분 업데이트한다(PATCH 시맨틱).
     */
    public void update(String email, Nickname nickname, String state, String city,
                       String keywords, String avatarUrl) {
        if (email != null) {
            this.email = email;
        }
        if (nickname != null) {
            setNickname(nickname);
        }
        if (state != null) {
            this.state = state;
        }
        if (city != null) {
            this.city = city;
        }
        if (keywords != null) {
            this.keywords = keywords;
        }
        if (avatarUrl != null) {
            this.avatarUrl = avatarUrl;
        }
    }

    private void setNickname(Nickname nickname) {
        this.nickname = nickname.value();
        this.nicknameKey = nickname.key();
    }

    public String getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public String getNickname() {
        return nickname;
    }

    public String getState() {
        return state;
    }

    public String getCity() {
        return city;
    }

    public String getKeywords() {
        return keywords;
    }

    public String getAvatarUrl() {
        return avatarUrl;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}
