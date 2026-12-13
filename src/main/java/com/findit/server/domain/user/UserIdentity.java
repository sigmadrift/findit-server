package com.findit.server.domain.user;

import jakarta.persistence.Access;
import jakarta.persistence.AccessType;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Objects;
import org.hibernate.annotations.CreationTimestamp;

/**
 * 외부 로그인 제공자(구글·카카오)의 계정 하나를 사용자 하나에 연결한다.
 * 제공자 안에서 계정을 가리키는 값은 제공자가 주는 고유 ID(구글 sub, 카카오 회원번호)다.
 */
@Entity
@Table(name = "user_identities")
@Access(AccessType.FIELD)
public class UserIdentity {

    /** 제공자 ID(google, kakao)와 그 제공자 안의 계정 ID. */
    @Embeddable
    public static class Key implements Serializable {

        @Column(name = "provider", nullable = false, length = 20)
        private String provider;

        @Column(name = "provider_user_id", nullable = false, length = 255)
        private String providerUserId;

        protected Key() {
            // for JPA
        }

        public Key(String provider, String providerUserId) {
            this.provider = provider;
            this.providerUserId = providerUserId;
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Key key
                && provider.equals(key.provider) && providerUserId.equals(key.providerUserId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(provider, providerUserId);
        }
    }

    @EmbeddedId
    private Key key;

    @Column(name = "user_id", nullable = false, length = 36)
    private String userId;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    protected UserIdentity() {
        // for JPA
    }

    public UserIdentity(Key key, String userId) {
        this.key = key;
        this.userId = userId;
    }

    public String getUserId() {
        return userId;
    }
}
