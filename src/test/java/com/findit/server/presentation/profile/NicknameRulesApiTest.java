package com.findit.server.presentation.profile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.findit.server.presentation.TestAccounts;
import com.findit.server.presentation.TestAccounts.Account;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** 닉네임은 한 사람만 쓰고, 운영진으로 보이는 이름은 누구도 쓰지 못한다. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class NicknameRulesApiTest {

    @Autowired
    MockMvc mvc;
    @Autowired
    ObjectMapper json;
    @Autowired
    JdbcTemplate jdbc;

    private ResultActions signUp(String nickname) throws Exception {
        return mvc.perform(post("/api/auth/signup").contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(Map.of(
                "email", "member-" + UUID.randomUUID() + "@example.com",
                "password", "password123", "nickname", nickname))));
    }

    private ResultActions rename(Account account, String nickname) throws Exception {
        return mvc.perform(patch("/api/profiles/" + account.id()).header("Authorization", account.bearer())
            .contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(Map.of("nickname", nickname))));
    }

    private ResultActions check(String nickname) throws Exception {
        return mvc.perform(get("/api/profiles/nickname-available").param("nickname", nickname));
    }

    @Test
    void 남이_쓰는_닉네임으로는_가입할_수_없고_계정도_생기지_않는다() throws Exception {
        Account first = TestAccounts.signUp(mvc, json, TestAccounts.uniqueNickname("Sunny"));
        Integer usersBefore = jdbc.queryForObject("SELECT count(*) FROM users", Integer.class);

        signUp(first.nickname()).andExpect(status().isBadRequest());
        signUp(first.nickname().toLowerCase().replace("-", "_")).andExpect(status().isBadRequest());

        assertThat(jdbc.queryForObject("SELECT count(*) FROM users", Integer.class)).isEqualTo(usersBefore);
    }

    @Test
    void 운영진으로_보이는_닉네임으로는_가입할_수_없다() throws Exception {
        signUp("찾아줘_운영자").andExpect(status().isBadRequest());
        signUp("Admin").andExpect(status().isBadRequest());
    }

    @Test
    void 닉네임을_남의_것이나_금지된_것으로_바꿀_수_없다() throws Exception {
        Account first = TestAccounts.signUp(mvc, json, TestAccounts.uniqueNickname("이웃"));
        Account second = TestAccounts.signUp(mvc, json, TestAccounts.uniqueNickname("주인"));

        rename(second, first.nickname()).andExpect(status().isBadRequest());
        rename(second, "관리자").andExpect(status().isBadRequest());

        mvc.perform(get("/api/profiles/" + second.id()))
            .andExpect(jsonPath("$.data.nickname").value(second.nickname()));
    }

    @Test
    void 내_닉네임은_그대로_두거나_대소문자만_바꿔_저장할_수_있다() throws Exception {
        Account account = TestAccounts.signUp(mvc, json, TestAccounts.uniqueNickname("sunny"));

        rename(account, account.nickname()).andExpect(status().isOk());
        rename(account, account.nickname().toUpperCase()).andExpect(status().isOk());
    }

    @Test
    void 닉네임_없이_가입한_사용자는_나중에_닉네임을_정한다() throws Exception {
        Account account = TestAccounts.signUp(mvc, json, null);
        String nickname = TestAccounts.uniqueNickname("늦게");

        rename(account, nickname).andExpect(status().isOk());

        check(nickname).andExpect(jsonPath("$.data.available").value(false));
    }

    @Test
    void 중복_확인은_쓸_수_없는_이유를_알려_준다() throws Exception {
        Account taken = TestAccounts.signUp(mvc, json, TestAccounts.uniqueNickname("선점"));

        check(TestAccounts.uniqueNickname("새이름"))
            .andExpect(jsonPath("$.data.available").value(true))
            .andExpect(jsonPath("$.data.message").doesNotExist());
        check(taken.nickname().toUpperCase())
            .andExpect(jsonPath("$.data.available").value(false))
            .andExpect(jsonPath("$.data.message").value("이미 쓰고 있는 닉네임입니다."));
        check("운영자")
            .andExpect(jsonPath("$.data.available").value(false))
            .andExpect(jsonPath("$.data.message").isNotEmpty());
        check("가")
            .andExpect(jsonPath("$.data.available").value(false));
    }

    @Test
    void 같은_키의_닉네임은_DB가_두_번째를_막는다() {
        String key = "dup" + UUID.randomUUID().toString().substring(0, 8);
        String insert = "INSERT INTO profiles (id, nickname, nickname_key, created_at, updated_at) VALUES (?, ?, ?, now(), now())";
        jdbc.update(insert, UUID.randomUUID().toString(), key, key);

        org.assertj.core.api.Assertions.assertThatThrownBy(
                () -> jdbc.update(insert, UUID.randomUUID().toString(), key.toUpperCase(), key))
            .isInstanceOf(org.springframework.dao.DuplicateKeyException.class);
    }
}
