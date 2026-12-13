package com.findit.server.infrastructure.oauth;

import com.fasterxml.jackson.databind.JsonNode;
import com.findit.server.exception.BadGatewayException;
import com.findit.server.exception.UnauthorizedException;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.util.StringUtils;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * 인가 코드 방식 로그인의 제공자 쪽 호출. 제공자마다 다른 값은 {@link OAuthProvider} 에 있다.
 * 코드·토큰·시크릿·이메일은 로그에 남기지 않는다.
 */
@Component
@EnableConfigurationProperties(OAuthProperties.class)
public class OAuthClient {

    private static final Logger log = LoggerFactory.getLogger(OAuthClient.class);

    private final RestTemplate restTemplate;
    private final OAuthProperties properties;

    public OAuthClient(@Qualifier("oauthRestTemplate") RestTemplate restTemplate, OAuthProperties properties) {
        this.restTemplate = restTemplate;
        this.properties = properties;
    }

    public List<OAuthProvider> enabledProviders() {
        return Arrays.stream(OAuthProvider.values())
            .filter(provider -> properties.enabledClient(provider) != null)
            .toList();
    }

    public Optional<OAuthProvider> findEnabled(String id) {
        return OAuthProvider.fromId(id).filter(provider -> properties.enabledClient(provider) != null);
    }

    public String authorizationUrl(OAuthProvider provider, String redirectUri, String state) {
        UriComponentsBuilder url = UriComponentsBuilder.fromHttpUrl(provider.authorizationUri)
            .queryParam("response_type", "code")
            .queryParam("client_id", client(provider).clientId())
            .queryParam("redirect_uri", redirectUri)
            .queryParam("state", state);
        if (provider.scope != null) {
            url.queryParam("scope", provider.scope);
        }
        return url.encode().build().toUriString();
    }

    /**
     * 인가 코드를 액세스 토큰으로 바꾸고 사용자 정보를 받는다.
     *
     * @throws UnauthorizedException 제공자가 코드를 거부했다(만료, 재사용, 주소 불일치 등)
     * @throws BadGatewayException   제공자가 응답하지 않거나 알 수 없는 응답을 줬다
     */
    public ProviderAccount fetchAccount(OAuthProvider provider, String code, String redirectUri) {
        String accessToken = text(exchangeCode(provider, code, redirectUri), "access_token");
        if (accessToken == null) {
            log.warn("OAuth token response has no access_token. provider={}", provider.id());
            throw unavailable(provider);
        }
        ProviderAccount account = provider.readAccount(userInfo(provider, accessToken));
        if (account.providerUserId() == null) {
            log.warn("OAuth user info has no account id. provider={}", provider.id());
            throw unavailable(provider);
        }
        return account;
    }

    private JsonNode exchangeCode(OAuthProvider provider, String code, String redirectUri) {
        OAuthProperties.Client client = client(provider);
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "authorization_code");
        form.add("client_id", client.clientId());
        if (StringUtils.hasText(client.clientSecret())) {
            form.add("client_secret", client.clientSecret());
        }
        form.add("redirect_uri", redirectUri);
        form.add("code", code);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
        headers.setAccept(List.of(MediaType.APPLICATION_JSON));
        try {
            return restTemplate.postForObject(provider.tokenUri, new HttpEntity<>(form, headers), JsonNode.class);
        } catch (HttpClientErrorException e) {
            log.info("OAuth code rejected. provider={}, status={}", provider.id(), e.getStatusCode().value());
            throw new UnauthorizedException("로그인 제공자가 인증을 거부했습니다. 다시 로그인해 주세요.");
        } catch (RestClientException e) {
            log.warn("OAuth token request failed. provider={}, error={}", provider.id(), e.getClass().getSimpleName());
            throw unavailable(provider);
        }
    }

    private JsonNode userInfo(OAuthProvider provider, String accessToken) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(accessToken);
        headers.setAccept(List.of(MediaType.APPLICATION_JSON));
        try {
            JsonNode body = restTemplate.exchange(provider.userInfoUri, HttpMethod.GET, new HttpEntity<>(headers),
                JsonNode.class).getBody();
            if (body == null) {
                throw unavailable(provider);
            }
            return body;
        } catch (RestClientException e) {
            log.warn("OAuth user info request failed. provider={}, error={}", provider.id(), e.getClass().getSimpleName());
            throw unavailable(provider);
        }
    }

    private OAuthProperties.Client client(OAuthProvider provider) {
        OAuthProperties.Client client = properties.enabledClient(provider);
        if (client == null) {
            throw new IllegalStateException("꺼진 로그인 제공자입니다: " + provider.id());
        }
        return client;
    }

    private static String text(JsonNode body, String field) {
        if (body == null || !body.hasNonNull(field)) {
            return null;
        }
        String value = body.get(field).asText();
        return value.isBlank() ? null : value;
    }

    private static BadGatewayException unavailable(OAuthProvider provider) {
        return new BadGatewayException("로그인 제공자(" + provider.id() + ")에 연결하지 못했습니다. 잠시 후 다시 시도해 주세요.");
    }
}
