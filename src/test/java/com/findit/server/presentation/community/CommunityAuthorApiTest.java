package com.findit.server.presentation.community;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.findit.server.presentation.TestAccounts;
import com.findit.server.presentation.TestAccounts.Account;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/** 글과 댓글의 작성자 이름은 요청이 아니라 로그인한 사용자의 프로필에서 온다. */
@SpringBootTest(properties = "security.api.enabled=true")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CommunityAuthorApiTest {

    @Autowired
    MockMvc mvc;
    @Autowired
    ObjectMapper json;

    @Test
    void 요청에_다른_닉네임을_넣어도_프로필_닉네임으로_저장된다() throws Exception {
        Account writer = TestAccounts.signUp(mvc, json, TestAccounts.uniqueNickname("글쓴이"));
        Account victim = TestAccounts.signUp(mvc, json, TestAccounts.uniqueNickname("운영자"));

        String postId = json.readTree(mvc.perform(post("/api/community").header("Authorization", writer.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of(
                    "title", "지갑 찾아요", "content", "역 근처", "authorNickname", victim.nickname()))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.data.authorNickname").value(writer.nickname()))
            .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8)).get("data").get("id").asText();
        mvc.perform(post("/api/community/" + postId + "/comments").header("Authorization", writer.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("content", "저도요", "authorNickname", victim.nickname()))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.data.authorNickname").value(writer.nickname()));

        mvc.perform(get("/api/community/" + postId))
            .andExpect(jsonPath("$.data.authorNickname").value(writer.nickname()))
            .andExpect(jsonPath("$.data.authorId").value(writer.id()));
        mvc.perform(get("/api/community/" + postId + "/comments"))
            .andExpect(jsonPath("$.data[0].authorNickname").value(writer.nickname()));
    }

    @Test
    void 닉네임이_없는_사용자는_글과_댓글을_쓸_수_없다() throws Exception {
        Account noNickname = TestAccounts.signUp(mvc, json, null);
        Account writer = TestAccounts.signUp(mvc, json, TestAccounts.uniqueNickname("글쓴이"));
        String postId = json.readTree(mvc.perform(post("/api/community").header("Authorization", writer.bearer())
                .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"제목\",\"content\":\"내용\"}"))
            .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8)).get("data").get("id").asText();

        mvc.perform(post("/api/community").header("Authorization", noNickname.bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"제목\",\"content\":\"내용\",\"authorNickname\":\"아무개\"}"))
            .andExpect(status().isForbidden());
        mvc.perform(post("/api/community/" + postId + "/comments").header("Authorization", noNickname.bearer())
                .contentType(MediaType.APPLICATION_JSON).content("{\"content\":\"댓글\",\"authorNickname\":\"아무개\"}"))
            .andExpect(status().isForbidden());
    }
}
