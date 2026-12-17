package com.findit.server.presentation.profile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.findit.server.presentation.TestAccounts;
import com.findit.server.presentation.TestAccounts.Account;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/** 남의 프로필에서 이메일·지역·키워드가 새지 않는다. 실제 보안 필터(API 키 포함)를 켠 채 확인한다. */
@SpringBootTest(properties = "security.api.enabled=true")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ProfilePrivacyApiTest {

    @Autowired
    MockMvc mvc;
    @Autowired
    ObjectMapper json;

    Account owner;

    @BeforeEach
    void signUpOwnerWithKeywords() throws Exception {
        owner = TestAccounts.signUp(mvc, json, TestAccounts.uniqueNickname("주인"));
        mvc.perform(post("/api/profiles").header("Authorization", owner.bearer())
                .contentType(MediaType.APPLICATION_JSON).content("{\"keywords\":\"지갑,에어팟\"}"))
            .andExpect(status().isCreated());
    }

    @Test
    void 비로그인은_어떤_프로필_경로로도_남의_이메일_지역_키워드를_받지_못한다() throws Exception {
        List<String> paths = List.of(
            "/api/profiles/" + owner.id(),
            "/api/profiles?nickname=" + owner.nickname(),
            "/api/profiles/nickname-available?nickname=" + owner.nickname(),
            "/api/profiles");
        for (String path : paths) {
            String body = mvc.perform(get(path)).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
            assertThat(body).as(path)
                .doesNotContain(owner.email())
                .doesNotContain("강남구")
                .doesNotContain("에어팟");
        }
    }

    @Test
    void 공개_프로필은_id_닉네임_아바타만_준다() throws Exception {
        JsonNode data = json.readTree(mvc.perform(get("/api/profiles/" + owner.id()))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8)).get("data");

        assertThat(data.fieldNames()).toIterable().containsExactlyInAnyOrder("id", "nickname", "avatarUrl");
        assertThat(data.get("nickname").asText()).isEqualTo(owner.nickname());
    }

    @Test
    void 남이_로그인해도_공개_프로필만_받는다() throws Exception {
        Account other = TestAccounts.signUp(mvc, json, TestAccounts.uniqueNickname("이웃"));

        String body = mvc.perform(get("/api/profiles/" + owner.id()).header("Authorization", other.bearer()))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        assertThat(body).doesNotContain(owner.email()).doesNotContain("에어팟");
    }

    @Test
    void 본인_정보는_본인만_auth_me_로_받는다() throws Exception {
        mvc.perform(get("/api/auth/me").header("Authorization", owner.bearer()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.email").value(owner.email()))
            .andExpect(jsonPath("$.data.city").value("강남구"))
            .andExpect(jsonPath("$.data.keywords").value("지갑,에어팟"));
        mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void 닉네임_중복_확인은_사용_가능_여부만_준다() throws Exception {
        mvc.perform(get("/api/profiles/nickname-available").param("nickname", owner.nickname()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.available").value(false))
            .andExpect(jsonPath("$.data.id").doesNotExist());
        mvc.perform(get("/api/profiles/nickname-available").param("nickname", TestAccounts.uniqueNickname("새")))
            .andExpect(jsonPath("$.data.available").value(true));
        // 마이페이지에서 본인 닉네임을 그대로 두고 확인하면 사용 가능이다.
        mvc.perform(get("/api/profiles/nickname-available").param("nickname", owner.nickname())
                .header("Authorization", owner.bearer()))
            .andExpect(jsonPath("$.data.available").value(true));
        mvc.perform(get("/api/profiles/nickname-available").param("nickname", " "))
            .andExpect(status().isBadRequest());
    }
}
