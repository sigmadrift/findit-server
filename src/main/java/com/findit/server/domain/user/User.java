package com.findit.server.domain.user;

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
 * 인증 사용자 애그리게이트 루트. 비밀번호는 항상 해시 형태로만 보관한다.
 * 구글·카카오로만 가입한 사용자는 비밀번호가 없고, 제공자가 검증된 이메일을 주지 않았으면 이메일도 없다.
 */
@Entity
@Table(name = "users")
@Access(AccessType.FIELD)
public class User {

    @Id
    @Column(name = "id", nullable = false, length = 36)
    private String id;

    @Column(name = "email", length = 255, unique = true)
    private String email;

    @Column(name = "password_hash", length = 255)
    private String passwordHash;

    /** 토큰 무효화용 버전. 로그아웃/비밀번호 변경/재설정 시 증가시켜 발급된 토큰을 무효화한다. */
    @Column(name = "token_version", nullable = false)
    private int tokenVersion;

    /** 이메일이 본인 것임을 확인한 시각. 이메일 가입은 확인하지 않으므로 null 로 시작한다. */
    @Column(name = "email_verified_at")
    private LocalDateTime emailVerifiedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    protected User() {
        // for JPA
    }

    private User(String id, String email, String passwordHash) {
        this.id = id;
        this.email = email;
        this.passwordHash = passwordHash;
    }

    /**
     * 신규 사용자를 생성한다. ID는 애플리케이션에서 UUID로 부여한다.
     *
     * @param email        정규화된(소문자/trim) 이메일
     * @param passwordHash BCrypt 등으로 해시된 비밀번호
     */
    public static User create(String email, String passwordHash) {
        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("이메일은 비어 있을 수 없습니다.");
        }
        if (passwordHash == null || passwordHash.isBlank()) {
            throw new IllegalArgumentException("비밀번호 해시는 비어 있을 수 없습니다.");
        }
        return new User(UUID.randomUUID().toString(), email.trim().toLowerCase(), passwordHash);
    }

    /**
     * 구글·카카오로 가입하는 사용자를 만든다. 비밀번호는 없다.
     *
     * @param verifiedEmail 제공자가 검증했다고 알려 준 이메일. 없으면 null
     */
    public static User createWithoutPassword(String verifiedEmail) {
        String email = verifiedEmail == null ? null : verifiedEmail.trim().toLowerCase();
        User user = new User(UUID.randomUUID().toString(), email, null);
        if (email != null) {
            user.markEmailVerified();
        }
        return user;
    }

    /** 이 이메일을 받는 사람이 본인임이 확인됐다(제공자가 검증했거나, 메일로 받은 링크를 썼다). */
    public void markEmailVerified() {
        if (emailVerifiedAt == null) {
            emailVerifiedAt = LocalDateTime.now();
        }
    }

    public boolean isEmailVerified() {
        return emailVerifiedAt != null;
    }

    public boolean hasPassword() {
        return passwordHash != null;
    }

    public void changePassword(String newPasswordHash) {
        if (newPasswordHash == null || newPasswordHash.isBlank()) {
            throw new IllegalArgumentException("비밀번호 해시는 비어 있을 수 없습니다.");
        }
        this.passwordHash = newPasswordHash;
    }

    /** 비밀번호를 없앤다. 다시 쓰려면 이메일로 재설정해야 한다. */
    public void clearPassword() {
        this.passwordHash = null;
    }

    /** 발급된 모든 액세스/리프레시 토큰을 무효화한다(토큰 버전 증가). */
    public void invalidateTokens() {
        this.tokenVersion++;
    }

    public String getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public int getTokenVersion() {
        return tokenVersion;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}
