package com.findit.server.presentation.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.findit.server.presentation.TestAccounts;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.findit.server.config.security.JwtTokenProvider;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponents;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * 구글·카카오 로그인을 실제 보안 필터(API 키 포함)와 DB 에 물려 확인한다. 제공자는 MockRestServiceServer 가 대신한다.
 * DB 를 다른 테스트와 함께 쓰므로 이메일과 제공자 ID 는 테스트마다 새로 만든다.
 */
@SpringBootTest(properties = {
    "security.api.enabled=true",
    "oauth.clients.google.client-id=google-client",
    "oauth.clients.google.client-secret=google-secret",
    "oauth.clients.kakao.client-id=kakao-rest-key"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OAuthLoginApiTest {

    private static final String GOOGLE_CALLBACK = "http://localhost:5173/auth/callback/google";
    private static final String KAKAO_CALLBACK = "http://localhost:5173/auth/callback/kakao";
    private static final AtomicInteger CLIENT = new AtomicInteger();

    @Autowired
    MockMvc mvc;
    @Autowired
    ObjectMapper json;
    @Autowired
    JwtTokenProvider tokenProvider;
    @Autowired
    @Qualifier("oauthRestTemplate")
    RestTemplate oauthRestTemplate;

    MockRestServiceServer providers;

    @BeforeEach
    void bindFakeProviders() {
        providers = MockRestServiceServer.bindTo(oauthRestTemplate).build();
    }

    @Test
    void 켜진_제공자만_API_키_없이_보인다() throws Exception {
        mvc.perform(get("/api/auth/oauth/providers"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.providers[0]").value("google"))
            .andExpect(jsonPath("$.data.providers[1]").value("kakao"))
            .andExpect(jsonPath("$.data.providers.length()").value(2));
        // 같은 보안 설정에서 데이터 API 는 API 키가 없으면 막힌다.
        mvc.perform(get("/api/found-items")).andExpect(status().isUnauthorized());
    }

    @Test
    void start_는_구글_인가_주소를_만든다() throws Exception {
        JsonNode started = start("google", GOOGLE_CALLBACK);

        UriComponents url = UriComponentsBuilder.fromUriString(started.get("authorizationUrl").asText()).build();
        assertThat(url.getScheme() + "://" + url.getHost() + url.getPath())
            .isEqualTo("https://accounts.google.com/o/oauth2/v2/auth");
        MultiValueMap<String, String> query = decoded(url);
        assertThat(query.toSingleValueMap()).containsExactlyInAnyOrderEntriesOf(Map.of(
            "response_type", "code",
            "client_id", "google-client",
            "redirect_uri", GOOGLE_CALLBACK,
            "scope", "openid email",
            "state", started.get("state").asText()));
    }

    @Test
    void start_는_카카오_인가_주소를_scope_없이_만든다() throws Exception {
        JsonNode started = start("kakao", KAKAO_CALLBACK);

        UriComponents url = UriComponentsBuilder.fromUriString(started.get("authorizationUrl").asText()).build();
        assertThat(url.getScheme() + "://" + url.getHost() + url.getPath())
            .isEqualTo("https://kauth.kakao.com/oauth/authorize");
        assertThat(decoded(url).toSingleValueMap()).containsExactlyInAnyOrderEntriesOf(Map.of(
            "response_type", "code",
            "client_id", "kakao-rest-key",
            "redirect_uri", KAKAO_CALLBACK,
            "state", started.get("state").asText()));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "https://evil.example/auth/callback/google",
        "http://localhost:5173/auth/callback/kakao",
        "http://localhost:5173/auth/callback/google/",
        "http://localhost:5173/auth/callback/google?next=/admin",
        "http://localhost:5173/auth/callback/google#x",
        "http://localhost:5173@evil.example/auth/callback/google",
        "http://localhost:5175/auth/callback/google",
        "/auth/callback/google",
        "not a url"
    })
    void 허용되지_않은_콜백_주소는_400(String redirectUri) throws Exception {
        mvc.perform(withBody(post("/api/auth/oauth/google/start"), Map.of("redirectUri", redirectUri)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void 변조되거나_만료되거나_다른_제공자의_state_는_400() throws Exception {
        String state = start("google", GOOGLE_CALLBACK).get("state").asText();
        String tampered = state.substring(0, state.length() - 2) + (state.endsWith("AA") ? "BB" : "AA");
        String expired = tokenProvider.createOAuthState("google", GOOGLE_CALLBACK, Duration.ofSeconds(-1));
        String kakaoState = start("kakao", KAKAO_CALLBACK).get("state").asText();
        String otherCallback = tokenProvider.createOAuthState("google", "http://localhost:5174/auth/callback/google",
            Duration.ofMinutes(10));

        for (String bad : new String[] {tampered, expired, kakaoState, otherCallback, "garbage"}) {
            login("google", "code", bad, GOOGLE_CALLBACK).andExpect(status().isBadRequest());
        }
        providers.verify(); // 제공자는 한 번도 불리지 않았다.
    }

    @Test
    void 처음_로그인하면_가입되고_받은_토큰으로_프로필을_채운_뒤_다시_로그인하면_같은_사용자다() throws Exception {
        String sub = newId();
        String nickname = TestAccounts.uniqueNickname("소셜");
        String email = sub + "@gmail.com";
        googleAnswers(sub, email.toUpperCase(), true);

        JsonNode first = data(googleLogin().andExpect(status().isOk())
            .andExpect(jsonPath("$.data.isNewUser").value(true))
            .andExpect(jsonPath("$.data.tokenType").value("Bearer"))
            .andExpect(jsonPath("$.data.user.email").value(email))
            .andExpect(jsonPath("$.data.user.nickname").doesNotExist())
            .andReturn().getResponse().getContentAsString());
        String userId = first.at("/user/id").asText();
        String accessToken = first.get("accessToken").asText();

        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + accessToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.id").value(userId));
        mvc.perform(withBody(patch("/api/profiles/" + userId), Map.of("nickname", nickname, "state", "서울특별시",
                "city", "강남구"))
                .header("Authorization", "Bearer " + accessToken))
            .andExpect(status().isOk());

        providers.reset();
        googleAnswers(sub, email, true);
        googleLogin().andExpect(status().isOk())
            .andExpect(jsonPath("$.data.isNewUser").value(false))
            .andExpect(jsonPath("$.data.user.id").value(userId))
            .andExpect(jsonPath("$.data.user.nickname").value(nickname))
            .andExpect(jsonPath("$.data.user.state").value("서울특별시"));
    }

    @Test
    void 검증된_이메일은_기존_이메일_계정에_연결되고_먼저_만들어진_비밀번호는_버린다() throws Exception {
        String email = newId() + "@example.com";
        String existingId = signUp(email, "password123");
        googleAnswers(newId(), email, true);

        googleLogin().andExpect(status().isOk())
            .andExpect(jsonPath("$.data.isNewUser").value(false))
            .andExpect(jsonPath("$.data.user.id").value(existingId))
            .andExpect(jsonPath("$.data.user.hasPassword").value(false));
        passwordLogin(email, "password123").andExpect(status().isUnauthorized());
    }

    @Test
    void 검증되지_않은_이메일은_기존_계정에_연결하지_않고_이메일_없이_가입한다() throws Exception {
        String email = newId() + "@example.com";
        String existingId = signUp(email, "password123");
        googleAnswers(newId(), email, "false");

        JsonNode created = data(googleLogin().andExpect(status().isOk())
            .andExpect(jsonPath("$.data.isNewUser").value(true))
            .andExpect(jsonPath("$.data.user.email").doesNotExist())
            .andReturn().getResponse().getContentAsString());
        assertThat(created.at("/user/id").asText()).isNotEqualTo(existingId);
    }

    @Test
    void 이메일을_주지_않은_카카오_사용자도_가입하고_탈퇴할_수_있다() throws Exception {
        long kakaoId = Math.abs(UUID.randomUUID().getMostSignificantBits());
        kakaoAnswers(kakaoId, "{\"email_needs_agreement\":true}");

        JsonNode created = data(kakaoLogin().andExpect(status().isOk())
            .andExpect(jsonPath("$.data.isNewUser").value(true))
            .andExpect(jsonPath("$.data.user.email").doesNotExist())
            .andReturn().getResponse().getContentAsString());
        String accessToken = created.get("accessToken").asText();
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + accessToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.id").value(created.at("/user/id").asText()));

        // 탈퇴하면 계정 연결도 지워져 같은 카카오 계정이 새로 가입된다.
        mvc.perform(delete("/api/auth/me").header("Authorization", "Bearer " + accessToken))
            .andExpect(status().isOk());
        providers.reset();
        kakaoAnswers(kakaoId, "{}");
        kakaoLogin().andExpect(status().isOk()).andExpect(jsonPath("$.data.isNewUser").value(true));
    }

    @Test
    void 소셜로만_가입한_사용자의_비밀번호_로그인은_틀린_비밀번호와_같은_응답이다() throws Exception {
        String email = newId() + "@gmail.com";
        googleAnswers(newId(), email, true);
        googleLogin().andExpect(status().isOk());

        String socialOnly = passwordLogin(email, "anything123")
            .andExpect(status().isUnauthorized()).andReturn().getResponse().getContentAsString();
        String unknown = passwordLogin(newId() + "@example.com", "anything123")
            .andExpect(status().isUnauthorized()).andReturn().getResponse().getContentAsString();
        assertThat(socialOnly).isEqualTo(unknown);
    }

    @Test
    void 제공자가_코드를_거부하면_401_장애면_502() throws Exception {
        providers.expect(requestTo("https://oauth2.googleapis.com/token"))
            .andRespond(withStatus(HttpStatus.BAD_REQUEST).contentType(MediaType.APPLICATION_JSON)
                .body("{\"error\":\"invalid_grant\"}"));
        googleLogin().andExpect(status().isUnauthorized()).andExpect(jsonPath("$.success").value(false));

        providers.reset();
        providers.expect(requestTo("https://kauth.kakao.com/oauth/token")).andRespond(withServerError());
        kakaoLogin().andExpect(status().isBadGateway()).andExpect(jsonPath("$.success").value(false));

        providers.reset();
        providers.expect(requestTo("https://oauth2.googleapis.com/token"))
            .andRespond(withSuccess("{\"access_token\":\"at\"}", MediaType.APPLICATION_JSON));
        providers.expect(requestTo("https://openidconnect.googleapis.com/v1/userinfo"))
            .andRespond(withServerError());
        googleLogin().andExpect(status().isBadGateway());
    }

    private void googleAnswers(String sub, String email, Object emailVerified) throws Exception {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "authorization_code");
        form.add("client_id", "google-client");
        form.add("client_secret", "google-secret");
        form.add("redirect_uri", GOOGLE_CALLBACK);
        form.add("code", "google-code");
        providers.expect(requestTo("https://oauth2.googleapis.com/token"))
            .andExpect(method(HttpMethod.POST))
            .andExpect(content().formData(form))
            .andRespond(withSuccess("{\"access_token\":\"google-at\",\"token_type\":\"Bearer\"}",
                MediaType.APPLICATION_JSON));
        providers.expect(requestTo("https://openidconnect.googleapis.com/v1/userinfo"))
            .andExpect(method(HttpMethod.GET))
            .andExpect(header("Authorization", "Bearer google-at"))
            .andRespond(withSuccess(json.writeValueAsString(Map.of(
                "sub", sub, "email", email, "email_verified", emailVerified, "name", "실명", "picture", "https://p")),
                MediaType.APPLICATION_JSON));
    }

    private void kakaoAnswers(long id, String kakaoAccount) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "authorization_code");
        form.add("client_id", "kakao-rest-key");
        form.add("redirect_uri", KAKAO_CALLBACK);
        form.add("code", "kakao-code");
        providers.expect(requestTo("https://kauth.kakao.com/oauth/token"))
            .andExpect(method(HttpMethod.POST))
            .andExpect(content().formData(form))
            .andRespond(withSuccess("{\"access_token\":\"kakao-at\",\"token_type\":\"bearer\"}",
                MediaType.APPLICATION_JSON));
        providers.expect(requestTo("https://kapi.kakao.com/v2/user/me"))
            .andExpect(header("Authorization", "Bearer kakao-at"))
            .andRespond(withSuccess("{\"id\":" + id + ",\"kakao_account\":" + kakaoAccount + "}",
                MediaType.APPLICATION_JSON));
    }

    private ResultActions googleLogin() throws Exception {
        return login("google", "google-code", start("google", GOOGLE_CALLBACK).get("state").asText(), GOOGLE_CALLBACK);
    }

    private ResultActions kakaoLogin() throws Exception {
        return login("kakao", "kakao-code", start("kakao", KAKAO_CALLBACK).get("state").asText(), KAKAO_CALLBACK);
    }

    private JsonNode start(String provider, String redirectUri) throws Exception {
        return data(mvc.perform(withBody(post("/api/auth/oauth/" + provider + "/start"), Map.of("redirectUri", redirectUri)))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString());
    }

    private ResultActions login(String provider, String code, String state, String redirectUri) throws Exception {
        return mvc.perform(withBody(post("/api/auth/oauth/" + provider + "/login"),
            Map.of("code", code, "state", state, "redirectUri", redirectUri)));
    }

    private String signUp(String email, String password) throws Exception {
        return data(mvc.perform(withBody(post("/api/auth/signup"), Map.of("email", email, "password", password)))
            .andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString()).at("/user/id").asText();
    }

    private ResultActions passwordLogin(String email, String password) throws Exception {
        return mvc.perform(withBody(post("/api/auth/login"), Map.of("email", email, "password", password)));
    }

    /** 인증 경로의 IP별 요청 수 제한에 걸리지 않게 요청마다 다른 클라이언트 IP 를 쓴다. */
    private MockHttpServletRequestBuilder withBody(MockHttpServletRequestBuilder request, Map<String, ?> body)
        throws Exception {
        return request.contentType(MediaType.APPLICATION_JSON)
            .header("X-Forwarded-For", "10.0." + (CLIENT.get() / 250) + "." + (CLIENT.incrementAndGet() % 250))
            .content(json.writeValueAsString(body));
    }

    private JsonNode data(String responseBody) {
        try {
            return json.readTree(responseBody).get("data");
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static MultiValueMap<String, String> decoded(UriComponents url) {
        MultiValueMap<String, String> decoded = new LinkedMultiValueMap<>();
        url.getQueryParams().forEach((key, values) -> values.forEach(value ->
            decoded.add(key, java.net.URLDecoder.decode(value, java.nio.charset.StandardCharsets.UTF_8))));
        return decoded;
    }

    private static String newId() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 16);
    }
}
