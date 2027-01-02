package com.findit.server.presentation.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.findit.server.infrastructure.storage.UploadProperties;
import com.findit.server.presentation.TestAccounts;
import com.findit.server.presentation.TestAccounts.Account;
import com.findit.server.presentation.TestImages;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/**
 * 탈퇴하면 글과 댓글은 "탈퇴한 사용자"의 것으로 남고, 나머지 흔적(공감, 북마크, 알림, 계정 연결, 재설정 토큰, 업로드 파일)은 지워진다.
 * 다른 사용자의 것은 그대로다.
 */
@SpringBootTest(properties = "security.api.enabled=true")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class WithdrawalApiTest {

    /** 사용자 ID 를 담는 표와 그 열. 탈퇴한 사용자의 행은 0건이어야 한다. */
    private static final Map<String, String> USER_COLUMNS = Map.of(
        "users", "id",
        "profiles", "id",
        "community_like", "user_id",
        "bookmark", "user_id",
        "notification", "user_id",
        "password_reset_tokens", "user_id",
        "user_identities", "user_id",
        "community", "author_id",
        "community_comment", "author_id",
        "community_report", "reporter_id");

    @Autowired
    MockMvc mvc;
    @Autowired
    ObjectMapper json;
    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    UploadProperties uploads;

    @Test
    void 탈퇴하면_글은_익명으로_남고_나머지_흔적은_지워진다() throws Exception {
        Account leaver = TestAccounts.signUp(mvc, json, TestAccounts.uniqueNickname("떠나는이"));
        Account stayer = TestAccounts.signUp(mvc, json, TestAccounts.uniqueNickname("남는이"));

        String leaverAvatar = upload(leaver, "/api/uploads/avatar");
        String leaverPhoto = upload(leaver, "/api/uploads/image");
        String stayerAvatar = upload(stayer, "/api/uploads/avatar");
        String leaverPost = createPost(leaver, List.of(leaverPhoto));
        String stayerPost = createPost(stayer, List.of());
        comment(leaver, leaverPost, "제가 쓴 댓글");
        comment(stayer, leaverPost, "남는 사람 댓글");
        mvc.perform(post("/api/community/" + stayerPost + "/likes").header("Authorization", leaver.bearer()))
            .andExpect(status().isOk());
        mvc.perform(post("/api/community/" + leaverPost + "/likes").header("Authorization", stayer.bearer()))
            .andExpect(status().isOk());
        mvc.perform(post("/api/community/" + stayerPost + "/reports").header("Authorization", leaver.bearer())
                .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"SPAM\"}"))
            .andExpect(status().isCreated());
        for (Account account : List.of(leaver, stayer)) {
            mvc.perform(post("/api/bookmarks").header("Authorization", account.bearer())
                    .contentType(MediaType.APPLICATION_JSON).content("{\"itemId\":\"F2026000001\"}"))
                .andExpect(status().is2xxSuccessful());
        }
        // 알림, 계정 연결, 재설정 토큰은 API 로 만들기 번거로워 표에 직접 넣는다.
        jdbc.update("INSERT INTO notification (id, user_id, type, title, created_at) VALUES (?, ?, 'keyword', '지갑', now())",
            UUID.randomUUID().toString(), leaver.id());
        jdbc.update("INSERT INTO user_identities (provider, provider_user_id, user_id, created_at) VALUES ('kakao', ?, ?, now())",
            UUID.randomUUID().toString(), leaver.id());
        jdbc.update("INSERT INTO password_reset_tokens (id, user_id, token_hash, expires_at, used, created_at) "
            + "VALUES (?, ?, 'hash', now(), false, now())", UUID.randomUUID().toString(), leaver.id());

        mvc.perform(delete("/api/auth/me").header("Authorization", leaver.bearer()))
            .andExpect(status().isOk());

        for (Map.Entry<String, String> table : USER_COLUMNS.entrySet()) {
            assertThat(jdbc.queryForObject("SELECT count(*) FROM " + table.getKey() + " WHERE " + table.getValue() + " = ?",
                Integer.class, leaver.id())).as(table.getKey()).isZero();
        }
        assertThat(jdbc.queryForObject("SELECT count(*) FROM community_report WHERE target_id = ?", Integer.class, stayerPost))
            .as("신고 자체는 남는다").isEqualTo(1);
        mvc.perform(post("/api/community/" + stayerPost + "/reports").header("Authorization", leaver.bearer())
                .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"SPAM\"}"))
            .andExpect(status().isUnauthorized()); // 탈퇴 전 토큰으로 다시 신고할 수 없다.
        mvc.perform(get("/api/community/" + leaverPost))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.authorId").doesNotExist())
            .andExpect(jsonPath("$.data.authorNickname").value("탈퇴한 사용자"))
            .andExpect(jsonPath("$.data.imageUrls").isEmpty())
            .andExpect(jsonPath("$.data.likeCount").value(1));
        mvc.perform(get("/api/community/" + leaverPost + "/comments"))
            .andExpect(jsonPath("$.data[0].authorNickname").value("탈퇴한 사용자"))
            .andExpect(jsonPath("$.data[0].authorId").doesNotExist())
            .andExpect(jsonPath("$.data[1].authorNickname").value(stayer.nickname()))
            .andExpect(jsonPath("$.data[1].authorId").value(stayer.id()));
        mvc.perform(get("/api/community/" + stayerPost))
            .andExpect(jsonPath("$.data.likeCount").value(0));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM bookmark WHERE user_id = ?", Integer.class, stayer.id())).isEqualTo(1);
        assertThat(file(leaverAvatar)).doesNotExist();
        assertThat(file(leaverPhoto)).doesNotExist();
        assertThat(file(leaverAvatar).getParent()).doesNotExist();
        assertThat(file(stayerAvatar)).exists();
    }

    private String upload(Account account, String path) throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "photo.png", "image/png", TestImages.png());
        return json.readTree(mvc.perform(multipart(path).file(file).header("Authorization", account.bearer()))
            .andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8)).get("data").get("url").asText();
    }

    private String createPost(Account account, List<String> imageUrls) throws Exception {
        JsonNode created = json.readTree(mvc.perform(post("/api/community").header("Authorization", account.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("title", "우산 주인 찾아요", "content", "버스에서", "imageUrls", imageUrls))))
            .andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
        return created.get("data").get("id").asText();
    }

    private void comment(Account account, String postId, String content) throws Exception {
        mvc.perform(post("/api/community/" + postId + "/comments").header("Authorization", account.bearer())
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("content", content))))
            .andExpect(status().isCreated());
    }

    /** 공개 URL(/uploads/avatars/{userId}/{파일}) 을 디스크 경로로 바꾼다. */
    private Path file(String publicUrl) {
        return Path.of(uploads.getDir()).resolve(publicUrl.substring(uploads.getPublicBase().length() + 1));
    }
}
