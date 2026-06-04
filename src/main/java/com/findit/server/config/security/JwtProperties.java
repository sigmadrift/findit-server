package com.findit.server.config.security;

import jakarta.annotation.PostConstruct;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.StringUtils;

@ConfigurationProperties(prefix = "security.jwt")
public class JwtProperties {

    /** HMAC-SHA256 서명 키. 최소 32바이트 이상이어야 한다. */
    private String secret;

    /** 액세스 토큰 만료(분). */
    private long accessExpMinutes = 60;

    /** 리프레시 토큰 만료(일). */
    private long refreshExpDays = 14;

    /** 절대 운영에서 사용해서는 안 되는 알려진 플레이스홀더 비밀키 값(접두사). */
    private static final String[] FORBIDDEN_SECRET_PREFIXES = {
        "dev-only-insecure-secret-",
        "local-dev-secret-"
    };

    @PostConstruct
    void validate() {
        if (!StringUtils.hasText(secret) || secret.getBytes().length < 32) {
            throw new IllegalStateException(
                "security.jwt.secret must be provided and be at least 32 bytes long");
        }
        for (String forbidden : FORBIDDEN_SECRET_PREFIXES) {
            if (secret.startsWith(forbidden)) {
                throw new IllegalStateException(
                    "security.jwt.secret must not use a known insecure placeholder value; "
                        + "provide a real secret via the JWT_SECRET environment variable");
            }
        }
    }

    public String getSecret() {
        return secret;
    }

    public void setSecret(String secret) {
        this.secret = secret;
    }

    public long getAccessExpMinutes() {
        return accessExpMinutes;
    }

    public void setAccessExpMinutes(long accessExpMinutes) {
        this.accessExpMinutes = accessExpMinutes;
    }

    public long getRefreshExpDays() {
        return refreshExpDays;
    }

    public void setRefreshExpDays(long refreshExpDays) {
        this.refreshExpDays = refreshExpDays;
    }
}
