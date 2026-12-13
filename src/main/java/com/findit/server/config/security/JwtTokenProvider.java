package com.findit.server.config.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Date;
import java.util.UUID;
import javax.crypto.SecretKey;

/**
 * JWT 액세스/리프레시 토큰 발급 및 검증. 상태 비저장(stateless).
 * SecurityConfig 에서 @Bean 으로 등록한다.
 */
public class JwtTokenProvider {

    private static final String CLAIM_TYPE = "type";
    private static final String CLAIM_VERSION = "ver";
    private static final String TYPE_ACCESS = "access";
    private static final String TYPE_REFRESH = "refresh";
    private static final String TYPE_OAUTH_STATE = "oauth_state";
    private static final String CLAIM_PROVIDER = "provider";
    private static final String CLAIM_REDIRECT_URI = "redirect_uri";

    private final SecretKey key;
    private final long accessExpMillis;
    private final long refreshExpMillis;

    public JwtTokenProvider(JwtProperties properties) {
        this.key = Keys.hmacShaKeyFor(properties.getSecret().getBytes(StandardCharsets.UTF_8));
        this.accessExpMillis = properties.getAccessExpMinutes() * 60_000L;
        this.refreshExpMillis = properties.getRefreshExpDays() * 24L * 60L * 60_000L;
    }

    public String createAccessToken(String userId, String email, int tokenVersion) {
        return buildToken(userId, email, TYPE_ACCESS, accessExpMillis, tokenVersion);
    }

    public String createRefreshToken(String userId, int tokenVersion) {
        return buildToken(userId, null, TYPE_REFRESH, refreshExpMillis, tokenVersion);
    }

    /** 액세스 토큰 만료(초). 프론트가 만료 타이밍 계산에 사용. */
    public long getAccessExpiresInSeconds() {
        return accessExpMillis / 1000L;
    }

    private String buildToken(String userId, String email, String type, long expMillis, int tokenVersion) {
        long now = System.currentTimeMillis();
        var builder = Jwts.builder()
            .subject(userId)
            .claim(CLAIM_TYPE, type)
            .claim(CLAIM_VERSION, tokenVersion)
            .issuedAt(new Date(now))
            .expiration(new Date(now + expMillis))
            .signWith(key);
        if (email != null) {
            builder.claim("email", email);
        }
        return builder.compact();
    }

    /**
     * 구글·카카오 로그인의 state. 서버에 저장하지 않고 서명으로 확인한다.
     * 제공자와 콜백 주소를 담아, 다른 제공자나 다른 주소로 돌아온 응답을 거부한다.
     */
    public String createOAuthState(String provider, String redirectUri, Duration ttl) {
        long now = System.currentTimeMillis();
        return Jwts.builder()
            .id(UUID.randomUUID().toString())
            .claim(CLAIM_TYPE, TYPE_OAUTH_STATE)
            .claim(CLAIM_PROVIDER, provider)
            .claim(CLAIM_REDIRECT_URI, redirectUri)
            .issuedAt(new Date(now))
            .expiration(new Date(now + ttl.toMillis()))
            .signWith(key)
            .compact();
    }

    /** 서명이 맞고 만료되지 않았으며 제공자와 콜백 주소가 같은 state 인지. */
    public boolean isValidOAuthState(String state, String provider, String redirectUri) {
        try {
            Claims claims = parseClaims(state);
            return TYPE_OAUTH_STATE.equals(claims.get(CLAIM_TYPE, String.class))
                && provider.equals(claims.get(CLAIM_PROVIDER, String.class))
                && redirectUri.equals(claims.get(CLAIM_REDIRECT_URI, String.class));
        } catch (JwtException | IllegalArgumentException ex) {
            return false;
        }
    }

    /** 유효한 액세스 토큰이면 userId(subject) 반환, 아니면 null. */
    public String validateAccessTokenAndGetUserId(String token) {
        return validateAndGetSubject(token, TYPE_ACCESS);
    }

    /** 유효한 리프레시 토큰이면 userId(subject) 반환, 아니면 null. */
    public String validateRefreshTokenAndGetUserId(String token) {
        return validateAndGetSubject(token, TYPE_REFRESH);
    }

    /** 토큰의 "ver" 클레임을 반환한다. 유효하지 않거나 타입이 다르면 null. */
    public Integer getTokenVersion(String token, boolean refresh) {
        try {
            Claims claims = parseClaims(token);
            String expectedType = refresh ? TYPE_REFRESH : TYPE_ACCESS;
            if (!expectedType.equals(claims.get(CLAIM_TYPE, String.class))) {
                return null;
            }
            return claims.get(CLAIM_VERSION, Integer.class);
        } catch (JwtException | IllegalArgumentException ex) {
            return null;
        }
    }

    private String validateAndGetSubject(String token, String expectedType) {
        try {
            Claims claims = parseClaims(token);
            if (!expectedType.equals(claims.get(CLAIM_TYPE, String.class))) {
                return null;
            }
            return claims.getSubject();
        } catch (JwtException | IllegalArgumentException ex) {
            return null;
        }
    }

    private Claims parseClaims(String token) {
        return Jwts.parser()
            .verifyWith(key)
            .build()
            .parseSignedClaims(token)
            .getPayload();
    }
}
