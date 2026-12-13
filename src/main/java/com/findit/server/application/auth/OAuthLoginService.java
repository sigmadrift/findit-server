package com.findit.server.application.auth;

import com.findit.server.application.auth.dto.OAuthLoginRequest;
import com.findit.server.application.auth.dto.OAuthLoginResponse;
import com.findit.server.application.auth.dto.OAuthProvidersResponse;
import com.findit.server.application.auth.dto.OAuthStartResponse;
import com.findit.server.config.FrontendOrigins;
import com.findit.server.config.security.JwtTokenProvider;
import com.findit.server.exception.InvalidRequestException;
import com.findit.server.exception.ResourceNotFoundException;
import com.findit.server.infrastructure.oauth.OAuthClient;
import com.findit.server.infrastructure.oauth.OAuthProvider;
import com.findit.server.infrastructure.oauth.ProviderAccount;
import java.net.URI;
import java.net.URISyntaxException;
import java.time.Duration;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 구글·카카오 인가 코드 방식 로그인. 클라이언트 시크릿은 서버에만 있고, 프론트는 코드와 state 만 넘긴다.
 * 제공자 호출은 DB 트랜잭션 밖에서 하고, 사용자를 찾거나 만드는 일만 {@link AuthApplicationService} 가 한 트랜잭션으로 한다.
 */
@Service
@RequiredArgsConstructor
public class OAuthLoginService {

    static final Duration STATE_TTL = Duration.ofMinutes(10);

    private final OAuthClient oauthClient;
    private final JwtTokenProvider tokenProvider;
    private final FrontendOrigins frontendOrigins;
    private final AuthApplicationService authService;

    public OAuthProvidersResponse providers() {
        return new OAuthProvidersResponse(oauthClient.enabledProviders().stream().map(OAuthProvider::id).toList());
    }

    public OAuthStartResponse start(String providerId, String redirectUri) {
        OAuthProvider provider = enabledProvider(providerId);
        requireCallbackUri(provider, redirectUri);
        String state = tokenProvider.createOAuthState(provider.id(), redirectUri, STATE_TTL);
        return new OAuthStartResponse(oauthClient.authorizationUrl(provider, redirectUri, state), state);
    }

    public OAuthLoginResponse login(String providerId, OAuthLoginRequest request) {
        OAuthProvider provider = enabledProvider(providerId);
        requireCallbackUri(provider, request.redirectUri());
        if (!tokenProvider.isValidOAuthState(request.state(), provider.id(), request.redirectUri())) {
            throw new InvalidRequestException("로그인 요청이 만료되었거나 올바르지 않습니다. 다시 시도해 주세요.");
        }
        ProviderAccount account = oauthClient.fetchAccount(provider, request.code(), request.redirectUri());
        return authService.loginWithProvider(provider.id(), account.providerUserId(), account.verifiedEmail());
    }

    private OAuthProvider enabledProvider(String providerId) {
        return oauthClient.findEnabled(providerId)
            .orElseThrow(() -> new ResourceNotFoundException("지원하지 않는 로그인 방식입니다."));
    }

    /** 콜백 주소는 프론트 출처에 있고 경로가 정확히 /auth/callback/{provider} 이며 쿼리·조각이 없어야 한다. */
    private void requireCallbackUri(OAuthProvider provider, String redirectUri) {
        URI uri;
        try {
            uri = new URI(redirectUri);
        } catch (URISyntaxException e) {
            throw invalidCallback();
        }
        if (uri.getScheme() == null || uri.getHost() == null || uri.getRawUserInfo() != null
            || uri.getRawQuery() != null || uri.getRawFragment() != null) {
            throw invalidCallback();
        }
        String origin = uri.getScheme() + "://" + uri.getHost() + (uri.getPort() == -1 ? "" : ":" + uri.getPort());
        boolean knownOrigin = frontendOrigins.browserOrigins().stream()
            .anyMatch(allowed -> allowed.toLowerCase(Locale.ROOT).equals(origin.toLowerCase(Locale.ROOT)));
        if (!knownOrigin || !("/auth/callback/" + provider.id()).equals(uri.getRawPath())) {
            throw invalidCallback();
        }
    }

    private static InvalidRequestException invalidCallback() {
        return new InvalidRequestException("허용되지 않은 콜백 주소입니다.");
    }
}
