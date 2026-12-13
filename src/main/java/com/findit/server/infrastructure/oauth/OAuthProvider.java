package com.findit.server.infrastructure.oauth;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.Arrays;
import java.util.Optional;

/**
 * 로그인 제공자마다 다른 것: 주소, scope, 시크릿이 꼭 있어야 하는지, 사용자 정보에서 ID 와 검증된 이메일을 꺼내는 방법.
 * 흐름은 {@link OAuthClient} 가 한 번만 쓴다.
 */
public enum OAuthProvider {

    /** OpenID Connect 사용자 정보: sub, email, email_verified(불리언이거나 "true" 문자열). */
    GOOGLE("google",
        "https://accounts.google.com/o/oauth2/v2/auth",
        "https://oauth2.googleapis.com/token",
        "https://openidconnect.googleapis.com/v1/userinfo",
        "openid email",
        true) {
        @Override
        ProviderAccount readAccount(JsonNode userInfo) {
            boolean verified = userInfo.path("email_verified").asBoolean(false);
            return new ProviderAccount(text(userInfo.path("sub")), verified ? text(userInfo.path("email")) : null);
        }
    },

    /**
     * 카카오 사용자 정보: id(회원번호), kakao_account.email, is_email_valid, is_email_verified.
     * scope 를 보내지 않으면 앱에 설정한 동의 항목을 묻는다. 이메일 동의 항목이 없거나 사용자가 거절하면 이메일이 오지 않는다.
     */
    KAKAO("kakao",
        "https://kauth.kakao.com/oauth/authorize",
        "https://kauth.kakao.com/oauth/token",
        "https://kapi.kakao.com/v2/user/me",
        null,
        false) {
        @Override
        ProviderAccount readAccount(JsonNode userInfo) {
            JsonNode account = userInfo.path("kakao_account");
            boolean verified = account.path("is_email_valid").asBoolean(false)
                && account.path("is_email_verified").asBoolean(false);
            return new ProviderAccount(text(userInfo.path("id")), verified ? text(account.path("email")) : null);
        }
    };

    private final String id;
    final String authorizationUri;
    final String tokenUri;
    final String userInfoUri;
    final String scope;
    final boolean requiresClientSecret;

    OAuthProvider(String id, String authorizationUri, String tokenUri, String userInfoUri, String scope,
                  boolean requiresClientSecret) {
        this.id = id;
        this.authorizationUri = authorizationUri;
        this.tokenUri = tokenUri;
        this.userInfoUri = userInfoUri;
        this.scope = scope;
        this.requiresClientSecret = requiresClientSecret;
    }

    /** 사용자 정보 응답에서 계정 ID 와, 제공자가 검증했다고 한 이메일만 꺼낸다. 이름·사진은 읽지 않는다. */
    abstract ProviderAccount readAccount(JsonNode userInfo);

    public String id() {
        return id;
    }

    public static Optional<OAuthProvider> fromId(String id) {
        return Arrays.stream(values()).filter(provider -> provider.id.equals(id)).findFirst();
    }

    private static String text(JsonNode node) {
        if (node.isMissingNode() || node.isNull() || node.isContainerNode()) {
            return null;
        }
        String value = node.asText().trim();
        return value.isEmpty() ? null : value;
    }
}
