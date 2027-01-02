package com.findit.server.presentation.community;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.findit.server.presentation.TestAccounts;
import com.findit.server.presentation.TestAccounts.Account;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** 답글과 댓글 알림을 API 로 확인한다. author 의 글에 commenter 가 뿌리 댓글을 달고 시작한다. */
@SpringBootTest(properties = {"security.api.enabled=true", "moderation.admin-emails=reply-moderator@example.com"})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CommunityReplyApiTest {

    private static final AtomicInteger CLIENT = new AtomicInteger();
    private static Account admin;

    @Autowired
    MockMvc mvc;
    @Autowired
    ObjectMapper json;
    @Autowired
    JdbcTemplate jdbc;

    Account author;
    Account commenter;
    Account third;
    String postId;
    String rootId;

    @BeforeEach
    void 글과_뿌리_댓글() throws Exception {
        if (admin == null) {
            admin = member("살핌이");
            // 관리자가 되는 실제 경로는 AdminAccessApiTest 가 확인한다. 여기서는 확인이 끝난 계정을 바로 만든다.
            jdbc.update("UPDATE users SET email = 'reply-moderator@example.com', email_verified_at = now() WHERE id = ?",
                admin.id());
        }
        author = member("글쓴이");
        commenter = member("댓글쓴이");
        third = member("이웃");
        postId = createPost(author);
        rootId = comment(commenter, "뿌리", false, null);
    }

    @Test
    void 답글은_뿌리_바로_뒤에_작성순으로_오고_답글의_답글은_뿌리에_붙는다() throws Exception {
        String secondRoot = comment(third, "둘째 뿌리", false, null);
        String lateRoot = comment(third, "셋째 뿌리", false, null);
        comment(author, "둘째의 답글", false, secondRoot);
        String reply = comment(author, "첫 답글", false, rootId);

        send(commenter, postId, "답글의 답글", false, reply)
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.data.parentId").value(rootId));

        List<String> threads = new ArrayList<>();
        comments(null).forEach(c -> threads.add(c.get("content").asText() + "<" + c.get("parentId").asText()));
        assertThat(threads).containsExactly(
            "뿌리<null", "첫 답글<" + rootId, "답글의 답글<" + rootId,
            "둘째 뿌리<null", "둘째의 답글<" + secondRoot,
            "셋째 뿌리<null");
        assertThat(comments(null).get(0).get("parentId").isNull()).isTrue();
        assertThat(comments(null).get(5).get("id").asText()).isEqualTo(lateRoot);
    }

    @Test
    void 다른_글의_댓글은_400_없거나_숨겨진_댓글은_404() throws Exception {
        String otherPost = createPost(author);
        send(third, otherPost, "엉뚱한 답글", false, rootId).andExpect(status().isBadRequest());
        send(third, postId, "없는 댓글에", false, UUID.randomUUID().toString()).andExpect(status().isNotFound());
        String reply = comment(author, "답글", false, rootId);

        hideComment(rootId);

        for (Account account : List.of(third, commenter, admin)) {
            send(account, postId, "숨겨진 댓글에", false, rootId).andExpect(status().isNotFound());
            send(account, postId, "숨겨진 댓글의 답글에", false, reply).andExpect(status().isNotFound());
        }
        assertThat(contents(admin)).containsExactly("뿌리", "답글");
        assertThat(contents(commenter)).containsExactly("뿌리", "답글");
        assertThat(contents(third)).as("뿌리가 보이지 않으면 답글도 보이지 않는다").isEmpty();
        report(third, "comments/" + reply).andExpect(status().isNotFound());
    }

    @Test
    void 뿌리에_단_비밀_답글은_뿌리_작성자와_글쓴이와_관리자만_읽는다() throws Exception {
        comment(third, "이웃의 답글", false, rootId);
        comment(author, "연락처는 이것", true, rootId);

        for (Account reader : List.of(commenter, author, admin)) {
            JsonNode reply = comments(reader).get(2);
            assertThat(reply.get("content").asText()).isEqualTo("연락처는 이것");
            assertThat(reply.get("readable").asBoolean()).isTrue();
            assertThat(reply.get("secret").asBoolean()).isTrue();
        }
        for (Account reader : new Account[] {third, member("남"), null}) {
            JsonNode reply = comments(reader).get(2);
            assertThat(reply.get("content").isNull()).isTrue();
            assertThat(reply.get("readable").asBoolean()).isFalse();
            assertThat(reply.get("parentId").asText()).isEqualTo(rootId);
        }
    }

    @Test
    void 다른_뿌리에_단_비밀_답글은_읽지_못한다() throws Exception {
        String otherRoot = comment(third, "남의 뿌리", false, null);
        comment(author, "남에게 한 비밀", true, otherRoot);

        assertThat(comments(commenter).get(2).get("readable").asBoolean()).isFalse();
        assertThat(comments(third).get(2).get("readable").asBoolean()).isTrue();
    }

    @Test
    void 답글에_단_비밀_답글은_그_답글의_작성자가_읽고_뿌리_작성자는_읽지_못한다() throws Exception {
        String reply = comment(third, "제가 본 것 같아요", false, rootId);
        comment(author, "연락처는 이것", true, reply);

        for (Account reader : List.of(third, author, admin)) {
            JsonNode secret = comments(reader).get(2);
            assertThat(secret.get("content").asText()).isEqualTo("연락처는 이것");
            assertThat(secret.get("readable").asBoolean()).isTrue();
        }
        for (Account reader : new Account[] {commenter, member("남"), null}) {
            JsonNode secret = comments(reader).get(2);
            assertThat(secret.get("content").isNull()).isTrue();
            assertThat(secret.get("readable").asBoolean()).isFalse();
        }

        mvc.perform(as(third, delete("/api/community/comments/" + reply))).andExpect(status().isOk());

        assertThat(contents(third)).as("답을 받은 답글을 지워도 받은 답은 읽는다").containsExactly("뿌리", "연락처는 이것");
        assertThat(comments(commenter).get(1).get("readable").asBoolean()).isFalse();
    }

    @Test
    void 자기_답글에_비밀로_이어_쓰면_작성자와_글쓴이와_관리자만_읽는다() throws Exception {
        String reply = comment(third, "답글", false, rootId);
        comment(third, "덧붙임", true, reply);

        for (Account reader : List.of(third, author, admin)) {
            assertThat(comments(reader).get(2).get("readable").asBoolean()).isTrue();
        }
        assertThat(comments(commenter).get(2).get("readable").asBoolean()).isFalse();
        assertThat(notifications(third)).isEmpty();
        assertThat(types(commenter)).as("첫 답글의 알림뿐이다").containsExactly("REPLY");
        assertThat(types(author)).containsExactly("COMMENT", "COMMENT", "COMMENT");
    }

    @Test
    void 답글은_답을_받는_사람의_닉네임을_싣는다() throws Exception {
        String reply = comment(third, "이웃의 답글", false, rootId);
        send(author, postId, "이웃에게", true, reply)
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.data.replyToNickname").value(third.nickname()));

        for (Account reader : new Account[] {author, commenter, null}) {
            JsonNode thread = comments(reader);
            assertThat(thread.get(0).get("replyToNickname").isNull()).isTrue();
            assertThat(thread.get(1).get("replyToNickname").asText()).isEqualTo(commenter.nickname());
            assertThat(thread.get(2).get("replyToNickname").asText()).isEqualTo(third.nickname());
        }
    }

    @Test
    void 뿌리를_지우면_답글과_신고와_알림도_지워진다() throws Exception {
        String reply = comment(author, "지워질 답글", false, rootId);
        String keptRoot = comment(third, "남는 뿌리", false, null);
        String keptReply = comment(author, "남는 답글", false, keptRoot);
        report(third, "comments/" + reply).andExpect(status().isCreated());
        report(commenter, "comments/" + keptReply).andExpect(status().isCreated());
        assertThat(notifications(commenter)).hasSize(1);
        assertThat(notifications(author)).hasSize(2);

        mvc.perform(as(commenter, delete("/api/community/comments/" + rootId))).andExpect(status().isOk());

        assertThat(contents(admin)).containsExactly("남는 뿌리", "남는 답글");
        assertThat(openReports(reply)).isZero();
        assertThat(openReports(keptReply)).isEqualTo(1);
        assertThat(notifications(commenter)).isEmpty();
        assertThat(messages(author)).containsExactly("남는 뿌리");
    }

    @Test
    void 답글만_지우면_뿌리는_남는다() throws Exception {
        String reply = comment(author, "지울 답글", false, rootId);

        mvc.perform(as(author, delete("/api/community/comments/" + reply))).andExpect(status().isOk());

        assertThat(contents(null)).containsExactly("뿌리");
    }

    @Test
    void 관리자가_뿌리를_REMOVE_하거나_글을_지워도_답글이_지워진다() throws Exception {
        String reply = comment(author, "답글", false, rootId);
        report(third, "comments/" + rootId).andExpect(status().isCreated());
        report(third, "comments/" + reply).andExpect(status().isCreated());

        mvc.perform(body(as(admin, post("/api/admin/reports/COMMENT/" + rootId + "/decision")), Map.of("action", "REMOVE")))
            .andExpect(status().isOk());

        assertThat(comments(admin)).isEmpty();
        assertThat(openReports(reply)).isZero();

        String nextRoot = comment(commenter, "다시", false, null);
        String nextReply = comment(third, "다시 답글", false, nextRoot);
        report(author, "comments/" + nextReply).andExpect(status().isCreated());
        mvc.perform(as(author, delete("/api/community/" + postId))).andExpect(status().isOk());

        assertThat(jdbc.queryForObject("SELECT count(*) FROM community_comment WHERE post_id = ?", Integer.class, postId)).isZero();
        assertThat(openReports(nextReply)).isZero();
        assertThat(notifications(author)).isEmpty();
        assertThat(notifications(commenter)).isEmpty();
    }

    @Test
    void 댓글은_글쓴이에게_COMMENT_뿌리에_단_답글은_뿌리_작성자에게_REPLY_로_알린다() throws Exception {
        JsonNode first = notifications(author).get(0);
        assertThat(first.get("type").asText()).isEqualTo("COMMENT");
        assertThat(first.get("itemType").asText()).isEqualTo("POST");
        assertThat(first.get("itemId").asText()).isEqualTo(postId);
        assertThat(first.get("title").asText()).isEqualTo("내 글에 새 댓글");
        assertThat(first.get("message").asText()).isEqualTo("뿌리");
        assertThat(first.get("keyword").isNull()).isTrue();
        assertThat(first.get("read").asBoolean()).isFalse();
        assertThat(first.get("createdAt").isTextual()).isTrue();

        comment(third, "이웃의 답글", false, rootId);

        assertThat(types(author)).containsExactly("COMMENT", "COMMENT");
        assertThat(types(commenter)).containsExactly("REPLY");
        JsonNode reply = notifications(commenter).get(0);
        assertThat(reply.get("itemType").asText()).isEqualTo("POST");
        assertThat(reply.get("itemId").asText()).isEqualTo(postId);
        assertThat(reply.get("title").asText()).isEqualTo("내 댓글에 새 답글");
        assertThat(reply.get("message").asText()).isEqualTo("이웃의 답글");
        assertThat(notifications(third)).isEmpty();
        mvc.perform(as(commenter, get("/api/notifications/unread-count"))).andExpect(jsonPath("$.data.count").value(1));
    }

    @Test
    void 답글에_답하면_뿌리_작성자가_아니라_그_답글의_작성자에게_REPLY_로_알린다() throws Exception {
        String reply = comment(third, "이웃의 답글", false, rootId);
        String authorReply = comment(author, "이웃에게", false, reply);

        assertThat(types(third)).containsExactly("REPLY");
        assertThat(messages(third)).containsExactly("이웃에게");
        assertThat(messages(commenter)).containsExactly("이웃의 답글");

        comment(third, "글쓴이에게", false, authorReply);

        assertThat(types(author)).as("글쓴이가 답을 받으면 REPLY 하나다").containsExactly("REPLY", "COMMENT", "COMMENT");
        assertThat(messages(commenter)).containsExactly("이웃의 답글");
    }

    @Test
    void 글쓴이가_자기_뿌리_댓글에_답글을_받으면_REPLY_하나만_받는다() throws Exception {
        String own = comment(author, "글쓴이의 뿌리", false, null);
        assertThat(messages(author)).as("자기 댓글은 알리지 않는다").containsExactly("뿌리");

        comment(author, "혼잣말", false, own);
        assertThat(messages(author)).containsExactly("뿌리");

        comment(third, "대답", false, own);
        assertThat(types(author)).containsExactly("REPLY", "COMMENT");
    }

    @Test
    void 자기_댓글에_답하면_글쓴이만_알림을_받는다() throws Exception {
        comment(commenter, "덧붙임", false, rootId);

        assertThat(notifications(commenter)).isEmpty();
        assertThat(types(author)).containsExactly("COMMENT", "COMMENT");
    }

    @Test
    void 작성_응답에_작성_시각이_실린다() throws Exception {
        JsonNode created = data(send(commenter, postId, "방금 쓴 댓글", false, null));

        assertThat(created.get("createdAt").isNull()).isFalse();
    }

    @Test
    void 비밀_댓글의_내용은_알림에_없고_긴_내용은_80자까지만_실린다() throws Exception {
        comment(third, "파란 지갑", true, rootId);
        for (Account recipient : List.of(author, commenter)) {
            assertThat(notifications(recipient).toString()).doesNotContain("파란");
            assertThat(messages(recipient).get(0)).isEqualTo("비밀 답글이 달렸어요");
        }

        comment(third, "가".repeat(80), false, rootId);
        assertThat(messages(commenter).get(0)).isEqualTo("가".repeat(80));
        comment(third, "나".repeat(1000), false, rootId);
        assertThat(messages(commenter).get(0)).isEqualTo("나".repeat(79) + "…");
        comment(third, "🎒".repeat(81), false, rootId);
        assertThat(messages(commenter).get(0)).isEqualTo("🎒".repeat(79) + "…");
    }

    @Test
    void 숨겨진_글에서는_알림이_생기지_않는다() throws Exception {
        for (int i = 0; i < 3; i++) {
            report(member("신고"), postId).andExpect(status().isCreated());
        }

        comment(admin, "관리자 답글", false, rootId);

        assertThat(notifications(commenter)).isEmpty();
        assertThat(messages(author)).containsExactly("뿌리");
    }

    @Test
    void 뿌리_작성자가_탈퇴해도_답글을_달고_읽을_수_있다() throws Exception {
        comment(author, "비밀 답글", true, rootId);
        mvc.perform(as(commenter, delete("/api/auth/me"))).andExpect(status().isOk());

        comment(third, "탈퇴 뒤 답글", true, rootId);

        for (Account reader : List.of(author, admin)) {
            assertThat(contents(reader)).containsExactly("뿌리", "비밀 답글", "탈퇴 뒤 답글");
        }
        for (Account reader : new Account[] {null, commenter}) {
            assertThat(comments(reader)).extracting(c -> c.get("readable").asBoolean()).containsExactly(true, false, false);
        }
        assertThat(types(author)).containsExactly("COMMENT", "COMMENT");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM notification WHERE user_id = ?", Integer.class, commenter.id()))
            .isZero();
    }

    @Test
    void 답을_받는_사람이_탈퇴하면_비밀_답글은_작성자와_글쓴이와_관리자만_읽는다() throws Exception {
        String reply = comment(third, "이웃의 답글", false, rootId);
        comment(author, "탈퇴 전 비밀", true, reply);
        mvc.perform(as(third, delete("/api/auth/me"))).andExpect(status().isOk());

        comment(author, "탈퇴 뒤 비밀", true, reply);

        for (Account reader : List.of(author, admin)) {
            assertThat(contents(reader)).containsExactly("뿌리", "이웃의 답글", "탈퇴 전 비밀", "탈퇴 뒤 비밀");
        }
        for (Account reader : new Account[] {commenter, third, null}) {
            assertThat(comments(reader)).extracting(c -> c.get("readable").asBoolean())
                .containsExactly(true, true, false, false);
        }
        JsonNode thread = comments(author);
        assertThat(thread.get(1).get("replyToNickname").asText()).isEqualTo(commenter.nickname());
        assertThat(thread.get(2).get("replyToNickname").isNull()).isTrue();
        assertThat(thread.get(3).get("replyToNickname").isNull()).isTrue();
        assertThat(messages(commenter)).containsExactly("이웃의 답글");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM community_comment WHERE reply_to_author_id = ? OR reply_to_nickname = ?",
            Integer.class, third.id(), third.nickname())).as("탈퇴한 사람의 ID 와 닉네임이 남지 않는다").isZero();
    }

    @Test
    void 글쓴이가_탈퇴한_글에도_댓글과_답글을_단다() throws Exception {
        mvc.perform(as(author, delete("/api/auth/me"))).andExpect(status().isOk());

        comment(third, "답글", true, rootId);

        assertThat(types(commenter)).containsExactly("REPLY");
        assertThat(contents(commenter)).containsExactly("뿌리", "답글");
    }

    @Test
    void 알림을_저장하지_못해도_댓글은_달린다() throws Exception {
        jdbc.execute("ALTER TABLE notification ADD CONSTRAINT reject_author CHECK (user_id <> '" + author.id() + "') NOT VALID");
        try {
            comment(third, "그래도 달린 댓글", false, null);
        } finally {
            jdbc.execute("ALTER TABLE notification DROP CONSTRAINT reject_author");
        }

        assertThat(contents(null)).containsExactly("뿌리", "그래도 달린 댓글");
        assertThat(messages(author)).containsExactly("뿌리");
    }

    @Test
    void 답글을_다는_사이_뿌리가_지워져도_답글은_달리거나_404_다() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            for (int round = 0; round < 20; round++) {
                String root = comment(commenter, "곧 지울 댓글", false, null);
                CyclicBarrier together = new CyclicBarrier(2);
                Future<Integer> reply = pool.submit(() -> {
                    together.await();
                    return send(third, postId, "답글", false, root).andReturn().getResponse().getStatus();
                });
                Future<Integer> removal = pool.submit(() -> {
                    together.await();
                    return mvc.perform(as(commenter, delete("/api/community/comments/" + root))).andReturn().getResponse().getStatus();
                });
                assertThat(removal.get()).isEqualTo(200);
                assertThat(reply.get()).isIn(201, 404);
            }
        } finally {
            pool.shutdownNow();
        }
        assertThat(contents(admin)).containsExactly("뿌리");
    }

    private Account member(String prefix) throws Exception {
        return TestAccounts.signUp(mvc, json, TestAccounts.uniqueNickname(prefix));
    }

    private String createPost(Account account) throws Exception {
        return createdId(mvc.perform(body(as(account, post("/api/community")), Map.of("title", "제목", "content", "내용"))));
    }

    private String comment(Account account, String content, boolean secret, String parentId) throws Exception {
        return createdId(send(account, postId, content, secret, parentId));
    }

    private ResultActions send(Account account, String toPost, String content, boolean secret, String parentId) throws Exception {
        Map<String, Object> request = new HashMap<>(Map.of("content", content, "secret", secret));
        request.put("parentId", parentId);
        return mvc.perform(body(as(account, post("/api/community/" + toPost + "/comments")), request));
    }

    private String createdId(ResultActions result) throws Exception {
        return data(result.andExpect(status().isCreated())).get("id").asText();
    }

    private void hideComment(String commentId) throws Exception {
        for (int i = 0; i < 3; i++) {
            report(member("신고"), "comments/" + commentId).andExpect(status().isCreated());
        }
    }

    /** target 은 글 ID 이거나 "comments/{댓글 ID}" 다. */
    private ResultActions report(Account account, String target) throws Exception {
        return mvc.perform(body(as(account, post("/api/community/" + target + "/reports")), Map.of("reason", "ABUSE")));
    }

    private int openReports(String commentId) {
        return jdbc.queryForObject("SELECT count(*) FROM community_report WHERE target_id = ? AND resolved_at IS NULL",
            Integer.class, commentId);
    }

    private JsonNode comments(Account viewer) throws Exception {
        return data(mvc.perform(as(viewer, get("/api/community/" + postId + "/comments"))).andExpect(status().isOk()));
    }

    private List<String> contents(Account viewer) throws Exception {
        return texts(comments(viewer), "content");
    }

    /** 최신순 알림. */
    private JsonNode notifications(Account account) throws Exception {
        return data(mvc.perform(as(account, get("/api/notifications"))).andExpect(status().isOk()));
    }

    private List<String> types(Account account) throws Exception {
        return texts(notifications(account), "type");
    }

    private List<String> messages(Account account) throws Exception {
        return texts(notifications(account), "message");
    }

    private static List<String> texts(JsonNode items, String field) {
        List<String> values = new ArrayList<>();
        items.forEach(item -> values.add(item.get(field).asText()));
        return values;
    }

    private JsonNode data(ResultActions result) throws Exception {
        return json.readTree(result.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8)).get("data");
    }

    /** account 가 null 이면 로그인하지 않은 요청이다. */
    private static MockHttpServletRequestBuilder as(Account account, MockHttpServletRequestBuilder request) {
        return account == null ? request : request.header("Authorization", account.bearer());
    }

    /** 신고의 IP별 요청 수 제한에 걸리지 않게 요청마다 다른 클라이언트 IP 를 쓴다. */
    private MockHttpServletRequestBuilder body(MockHttpServletRequestBuilder request, Map<String, ?> body) throws Exception {
        int client = CLIENT.incrementAndGet();
        return request.contentType(MediaType.APPLICATION_JSON)
            .header("X-Forwarded-For", "10.2." + (client / 250) + "." + (client % 250))
            .content(json.writeValueAsString(body));
    }
}
