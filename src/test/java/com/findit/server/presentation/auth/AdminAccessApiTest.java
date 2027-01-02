package com.findit.server.presentation.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.findit.server.infrastructure.mail.EmailService;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.client.RestTemplate;

/** 관리자 이메일을 쓴다고 관리자가 되지 않는다. 그 이메일의 소유가 확인된 계정만 관리자다. */
@SpringBootTest(properties = {
    "security.api.enabled=true",
    "moderation.admin-emails=admin-signup@example.com, Admin-Google@Example.com ,admin-reset@example.com,admin-unverified@example.com",
    "oauth.clients.google.client-id=google-client",
    "oauth.clients.google.client-secret=google-secret"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminAccessApiTest {

    private static final String CALLBACK = "http://localhost:5173/auth/callback/google";
    private static final AtomicInteger CLIENT = new AtomicInteger();

    @Autowired
    MockMvc mvc;
    @Autowired
    ObjectMapper json;
    @Autowired
    @Qualifier("oauthRestTemplate")
    RestTemplate oauthRestTemplate;
    @MockBean
    EmailService mail;

    MockRestServiceServer google;

    @BeforeEach
    void bindFakeGoogle() {
        google = MockRestServiceServer.bindTo(oauthRestTemplate).build();
    }

    @Test
    void 관리자_이메일로_가입하고_로그인만_하면_관리자가_아니다() throws Exception {
        JsonNode signedUp = signUp("admin-signup@example.com");
        JsonNode loggedIn = data(send("/api/auth/login", Map.of("email", "admin-signup@example.com", "password", "password123")));

        assertThat(signedUp.at("/user/admin").asBoolean()).isFalse();
        assertThat(loggedIn.at("/user/admin").asBoolean()).isFalse();
        expectNotAdmin(loggedIn);
    }

    @Test
    void 구글이_이메일을_검증하면_관리자이고_먼저_가입해_둔_사람의_토큰은_아니다() throws Exception {
        JsonNode squatter = signUp("admin-google@example.com");

        JsonNode owner = googleLogin("admin-google@example.com", true);

        assertThat(owner.at("/user/id")).as("같은 계정이다").isEqualTo(squatter.at("/user/id"));
        assertThat(owner.at("/user/admin").asBoolean()).isTrue();
        expectAdmin(owner);
        expectNotAdmin(squatter);

        JsonNode refreshed = data(send("/api/auth/refresh", Map.of("refreshToken", owner.get("refreshToken").asText())));
        assertThat(refreshed.at("/user/admin").asBoolean()).isTrue();
        expectAdmin(refreshed);
    }

    @Test
    void 메일로_받은_링크로_비밀번호를_정하면_관리자이고_먼저_가입해_둔_사람의_토큰은_아니다() throws Exception {
        JsonNode squatter = signUp("admin-reset@example.com");
        send("/api/auth/request-password-reset", Map.of("email", "admin-reset@example.com")).andExpect(status().isOk());
        ArgumentCaptor<String> link = ArgumentCaptor.forClass(String.class);
        verify(mail).sendPasswordResetEmail(eq("admin-reset@example.com"), link.capture());
        expectNotAdmin(squatter); // 메일을 요청한 것만으로는 달라지지 않는다.

        send("/api/auth/reset-password", Map.of("token", link.getValue().split("token=")[1], "newPassword", "new-password123"))
            .andExpect(status().isOk());

        JsonNode owner = data(send("/api/auth/login", Map.of("email", "admin-reset@example.com", "password", "new-password123")));
        assertThat(owner.at("/user/admin").asBoolean()).isTrue();
        expectAdmin(owner);
        expectNotAdmin(squatter);
    }

    @Test
    void 구글이_검증하지_않은_이메일이나_목록에_없는_이메일은_관리자가_아니다() throws Exception {
        expectNotAdmin(googleLogin("admin-unverified@example.com", false));
        google.reset();
        expectNotAdmin(googleLogin("member-" + UUID.randomUUID() + "@example.com", true));
    }

    private void expectAdmin(JsonNode tokens) throws Exception {
        String bearer = "Bearer " + tokens.get("accessToken").asText();
        mvc.perform(get("/api/auth/me").header("Authorization", bearer)).andExpect(jsonPath("$.data.admin").value(true));
        mvc.perform(get("/api/admin/reports").header("Authorization", bearer)).andExpect(status().isOk());
    }

    private void expectNotAdmin(JsonNode tokens) throws Exception {
        String bearer = "Bearer " + tokens.get("accessToken").asText();
        mvc.perform(get("/api/auth/me").header("Authorization", bearer))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.admin").value(false));
        mvc.perform(get("/api/admin/reports").header("Authorization", bearer)).andExpect(status().isForbidden());
    }

    private JsonNode signUp(String email) throws Exception {
        return data(send("/api/auth/signup", Map.of("email", email, "password", "password123")));
    }

    private JsonNode googleLogin(String email, boolean verified) throws Exception {
        google.expect(requestTo("https://oauth2.googleapis.com/token"))
            .andRespond(withSuccess("{\"access_token\":\"google-at\"}", MediaType.APPLICATION_JSON));
        google.expect(requestTo("https://openidconnect.googleapis.com/v1/userinfo"))
            .andRespond(withSuccess(json.writeValueAsString(Map.of(
                "sub", UUID.randomUUID().toString(), "email", email, "email_verified", verified)), MediaType.APPLICATION_JSON));
        String state = data(send("/api/auth/oauth/google/start", Map.of("redirectUri", CALLBACK))).get("state").asText();
        return data(send("/api/auth/oauth/google/login", Map.of("code", "code", "state", state, "redirectUri", CALLBACK)));
    }

    /** 인증 경로의 IP별 요청 수 제한에 걸리지 않게 요청마다 다른 클라이언트 IP 를 쓴다. */
    private ResultActions send(String path, Map<String, ?> body) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON)
            .header("X-Forwarded-For", "10.2.0." + CLIENT.incrementAndGet())
            .content(json.writeValueAsString(body)));
    }

    private JsonNode data(ResultActions result) throws Exception {
        return json.readTree(result.andExpect(status().is2xxSuccessful())
            .andReturn().getResponse().getContentAsString()).get("data");
    }
}
