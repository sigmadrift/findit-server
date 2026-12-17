package com.findit.server.presentation;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** API 로 가입해 토큰을 받는다. 테스트끼리 DB 를 같이 쓰므로 이메일과 닉네임은 매번 새로 만든다. */
public final class TestAccounts {

    public record Account(String id, String email, String nickname, String bearer) {
    }

    private TestAccounts() {
    }

    public static String uniqueNickname(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().substring(0, 8);
    }

    /** nickname 이 null 이면 닉네임 없이 가입한다(소셜 가입 직후와 같은 상태). */
    public static Account signUp(MockMvc mvc, ObjectMapper json, String nickname) throws Exception {
        String email = "member-" + UUID.randomUUID() + "@example.com";
        Map<String, String> body = new HashMap<>(Map.of(
            "email", email, "password", "password123", "state", "서울특별시", "city", "강남구"));
        if (nickname != null) {
            body.put("nickname", nickname);
        }
        JsonNode data = json.readTree(mvc.perform(post("/api/auth/signup")
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(body)))
            .andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8)).get("data");
        return new Account(data.get("user").get("id").asText(), email, nickname,
            "Bearer " + data.get("accessToken").asText());
    }
}
