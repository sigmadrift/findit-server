package com.findit.server.presentation.community;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.findit.server.presentation.TestAccounts;
import com.findit.server.presentation.TestAccounts.Account;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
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

/** 신고와 자동 숨김, 관리자 판정, 비밀 댓글을 API 로 확인한다. DB 를 다른 테스트와 함께 쓰므로 대상은 매번 새로 만든다. */
@SpringBootTest(properties = {"security.api.enabled=true", "moderation.admin-emails=moderator@example.com"})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CommunityModerationApiTest {

    private static final AtomicInteger CLIENT = new AtomicInteger();
    private static Account admin;

    @Autowired
    MockMvc mvc;
    @Autowired
    ObjectMapper json;
    @Autowired
    JdbcTemplate jdbc;

    Account author;
    Account stranger;

    @BeforeEach
    void accounts() throws Exception {
        if (admin == null) {
            admin = member("살핌이");
            // 관리자가 되는 실제 경로는 AdminAccessApiTest 가 확인한다. 여기서는 확인이 끝난 계정을 바로 만든다.
            jdbc.update("UPDATE users SET email = 'moderator@example.com', email_verified_at = now() WHERE id = ?", admin.id());
        }
        author = member("글쓴이");
        stranger = member("이웃");
    }

    @Test
    void 세_번째_신고에서_글이_숨겨져_작성자와_관리자에게만_보인다() throws Exception {
        String word = "낱말" + UUID.randomUUID().toString().substring(0, 8);
        String postId = createPost(author, word, word);
        String commentId = createComment(stranger, postId, "댓글", false);

        report(member("신고"), postId, "SPAM").andExpect(status().isCreated());
        report(member("신고"), postId, "ABUSE").andExpect(status().isCreated());
        assertThat(publicListings(word)).allSatisfy(ids -> assertThat(ids).contains(postId));
        mvc.perform(get("/api/community/" + postId)).andExpect(status().isOk())
            .andExpect(jsonPath("$.data.hidden").value(false));

        report(member("신고"), postId, "OTHER").andExpect(status().isCreated());

        assertThat(publicListings(word)).allSatisfy(ids -> assertThat(ids).doesNotContain(postId));
        mvc.perform(get("/api/community").param("tag", word)).andExpect(jsonPath("$.totalElements").value(0));
        for (String path : List.of("/api/community/" + postId, "/api/community/" + postId + "/comments")) {
            mvc.perform(get(path)).andExpect(status().isNotFound());
            mvc.perform(as(stranger, get(path))).andExpect(status().isNotFound());
            mvc.perform(as(author, get(path))).andExpect(status().isOk());
            mvc.perform(as(admin, get(path))).andExpect(status().isOk());
        }
        for (Account allowed : List.of(author, admin)) {
            mvc.perform(as(allowed, get("/api/community/" + postId))).andExpect(jsonPath("$.data.hidden").value(true));
        }
        mvc.perform(as(author, get("/api/community/me/posts"))).andExpect(jsonPath("$.data[0].hidden").value(true));

        // 볼 수 없는 사람은 그 글에 아무것도 할 수 없고, 자기 댓글 목록에서도 제목을 볼 수 없다.
        mvc.perform(as(stranger, post("/api/community/" + postId + "/likes"))).andExpect(status().isNotFound());
        mvc.perform(body(as(stranger, post("/api/community/" + postId + "/comments")), Map.of("content", "또")))
            .andExpect(status().isNotFound());
        mvc.perform(body(as(stranger, put("/api/community/" + postId)), Map.of("title", "t", "content", "c")))
            .andExpect(status().isNotFound());
        report(stranger, postId, "SPAM").andExpect(status().isNotFound());
        reportComment(member("신고"), commentId).andExpect(status().isNotFound());
        mvc.perform(as(stranger, get("/api/community/me/comments")))
            .andExpect(jsonPath("$.data[0].postTitle").value("(숨겨진 글)"))
            .andExpect(jsonPath("$.data[0].content").value("댓글"));
    }

    @Test
    void 작성자가_숨겨진_글을_고쳐도_숨김은_풀리지_않는다() throws Exception {
        String postId = hiddenPost();

        mvc.perform(body(as(author, put("/api/community/" + postId)), Map.of("title", "고친 제목", "content", "고친 내용")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.hidden").value(true));

        mvc.perform(get("/api/community/" + postId)).andExpect(status().isNotFound());
    }

    @Test
    void 숨겨진_댓글은_댓글_작성자와_관리자에게만_보인다() throws Exception {
        String postId = createPost(author, "제목", null);
        String commentId = createComment(stranger, postId, "문제 댓글", false);
        createComment(author, postId, "멀쩡한 댓글", false);
        for (int i = 0; i < 3; i++) {
            reportComment(member("신고"), commentId).andExpect(status().isCreated());
        }

        assertThat(commentContents(null, postId)).containsExactly("멀쩡한 댓글");
        assertThat(commentContents(author, postId)).containsExactly("멀쩡한 댓글");
        assertThat(commentContents(stranger, postId)).containsExactly("문제 댓글", "멀쩡한 댓글");
        assertThat(commentContents(admin, postId)).containsExactly("문제 댓글", "멀쩡한 댓글");
        mvc.perform(as(stranger, get("/api/community/" + postId + "/comments")))
            .andExpect(jsonPath("$.data[0].hidden").value(true))
            .andExpect(jsonPath("$.data[1].hidden").value(false));
    }

    @Test
    void KEEP_이면_다시_보이고_판정된_신고는_세지_않는다() throws Exception {
        String postId = createPost(author, "제목", null);
        Account first = member("신고");
        report(first, postId, "SPAM").andExpect(status().isCreated());
        report(member("신고"), postId, "SPAM").andExpect(status().isCreated());
        report(member("신고"), postId, "SPAM").andExpect(status().isCreated());

        decide("POST", postId, "KEEP").andExpect(status().isOk());

        mvc.perform(get("/api/community/" + postId)).andExpect(status().isOk())
            .andExpect(jsonPath("$.data.hidden").value(false));
        assertThat(target("OPEN", postId)).isNull();
        JsonNode resolved = target("RESOLVED", postId);
        assertThat(resolved.get("reportCount").asInt()).isEqualTo(3);
        assertThat(resolved.get("resolution").asText()).isEqualTo("KEEP");
        assertThat(resolved.get("resolvedAt").isTextual()).isTrue();
        assertThat(resolved.get("targetDeleted").asBoolean()).isFalse();
        assertThat(resolved.get("excerpt").asText()).isEqualTo("내용");
        report(first, postId, "SPAM").andExpect(status().isConflict());
        report(member("신고"), postId, "SPAM").andExpect(status().isCreated());
        report(member("신고"), postId, "SPAM").andExpect(status().isCreated());
        mvc.perform(get("/api/community/" + postId)).andExpect(status().isOk());
        report(member("신고"), postId, "SPAM").andExpect(status().isCreated());
        mvc.perform(get("/api/community/" + postId)).andExpect(status().isNotFound());
    }

    @Test
    void REMOVE_면_글과_댓글이_지워지고_판정_기록만_남는다() throws Exception {
        String postId = hiddenPost();
        String commentId = createComment(author, postId, "댓글", false);
        reportComment(admin, commentId).andExpect(status().isCreated());

        decide("POST", postId, "REMOVE").andExpect(status().isOk());

        mvc.perform(as(author, get("/api/community/" + postId))).andExpect(status().isNotFound());
        mvc.perform(as(admin, get("/api/community/" + postId))).andExpect(status().isNotFound());
        assertThat(target("OPEN", postId)).isNull();
        assertThat(target("OPEN", commentId)).as("함께 지워진 댓글의 신고").isNull();
        JsonNode resolved = target("RESOLVED", postId);
        assertThat(resolved.get("postTitle").asText()).isEqualTo("(삭제된 글)");
        assertThat(resolved.get("resolution").asText()).isEqualTo("REMOVE");
        assertThat(resolved.get("resolvedAt").isTextual()).isTrue();
        assertThat(resolved.get("targetDeleted").asBoolean()).isTrue();
        assertThat(resolved.get("excerpt").isNull()).isTrue();
        assertThat(resolved.get("authorNickname").isNull()).isTrue();
        assertThat(resolved.get("hidden").asBoolean()).isFalse();
        decide("POST", postId, "KEEP").andExpect(status().isNotFound());
    }

    @Test
    void 댓글을_REMOVE_하면_댓글만_지워진다() throws Exception {
        String postId = createPost(author, "남는 글", null);
        String commentId = createComment(stranger, postId, "지울 댓글", false);
        createComment(stranger, postId, "남는 댓글", false);
        reportComment(author, commentId).andExpect(status().isCreated());

        decide("COMMENT", commentId, "REMOVE").andExpect(status().isOk());

        assertThat(commentContents(admin, postId)).containsExactly("남는 댓글");
        JsonNode resolved = target("RESOLVED", commentId);
        assertThat(resolved.get("postTitle").asText()).isEqualTo("남는 글");
        assertThat(resolved.get("resolution").asText()).isEqualTo("REMOVE");
        assertThat(resolved.get("targetDeleted").asBoolean()).isTrue();
        assertThat(resolved.get("excerpt").isNull()).isTrue();
    }

    @Test
    void 작성자가_지운_글과_댓글의_신고는_목록에서_빠진다() throws Exception {
        String postId = createPost(author, "제목", null);
        String keptPostId = createPost(author, "제목", null);
        String commentId = createComment(author, keptPostId, "댓글", false);
        report(stranger, postId, "SPAM").andExpect(status().isCreated());
        reportComment(stranger, commentId).andExpect(status().isCreated());
        assertThat(target("OPEN", postId)).isNotNull();
        assertThat(target("OPEN", commentId)).isNotNull();

        mvc.perform(as(author, delete("/api/community/" + postId))).andExpect(status().isOk());
        mvc.perform(as(author, delete("/api/community/comments/" + commentId))).andExpect(status().isOk());

        assertThat(target("OPEN", postId)).isNull();
        assertThat(target("OPEN", commentId)).isNull();
    }

    @Test
    void 본인_중복_없는_대상_잘못된_신고는_거절한다() throws Exception {
        String postId = createPost(author, "제목", null);
        String commentId = createComment(author, postId, "댓글", false);

        report(author, postId, "SPAM").andExpect(status().isBadRequest());
        reportComment(author, commentId).andExpect(status().isBadRequest());
        report(stranger, postId, "SPAM").andExpect(status().isCreated());
        report(stranger, postId, "ABUSE").andExpect(status().isConflict());
        reportComment(stranger, commentId).andExpect(status().isCreated());
        reportComment(stranger, commentId).andExpect(status().isConflict());
        report(stranger, UUID.randomUUID().toString(), "SPAM").andExpect(status().isNotFound());
        reportComment(stranger, UUID.randomUUID().toString()).andExpect(status().isNotFound());

        String path = "/api/community/" + postId + "/reports";
        mvc.perform(body(post(path), Map.of("reason", "SPAM"))).andExpect(status().isUnauthorized());
        Account other = member("신고");
        mvc.perform(body(as(other, post(path)), Map.of("reason", "BORING"))).andExpect(status().isBadRequest());
        mvc.perform(body(as(other, post(path)), Map.of("detail", "사유 없음"))).andExpect(status().isBadRequest());
        mvc.perform(body(as(other, post(path)), Map.of("reason", "OTHER", "detail", "가".repeat(301))))
            .andExpect(status().isBadRequest());
        mvc.perform(body(as(other, post(path)), Map.of("reason", "OTHER", "detail", "가".repeat(300))))
            .andExpect(status().isCreated());
    }

    @Test
    void 동시에_들어온_세_신고도_빠짐없이_세어_숨긴다() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(3);
        try {
            for (int round = 0; round < 10; round++) {
                String postId = createPost(author, "제목", null);
                CyclicBarrier together = new CyclicBarrier(3);
                List<Callable<Integer>> reports = new ArrayList<>();
                for (int i = 0; i < 3; i++) {
                    Account reporter = member("신고");
                    reports.add(() -> {
                        together.await();
                        return report(reporter, postId, "SPAM").andReturn().getResponse().getStatus();
                    });
                }
                for (Future<Integer> result : pool.invokeAll(reports)) {
                    assertThat(result.get()).isEqualTo(201);
                }
                mvc.perform(get("/api/community/" + postId)).andExpect(status().isNotFound());
            }
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void 한_곳에서_신고를_쏟아내면_429() throws Exception {
        String client = "192.0.2.77";
        String path = "/api/community/" + UUID.randomUUID() + "/reports";
        for (int i = 0; i < 10; i++) {
            mvc.perform(body(as(stranger, post(path)), Map.of("reason", "SPAM"), client)).andExpect(status().isNotFound());
        }
        mvc.perform(body(as(stranger, post(path)), Map.of("reason", "SPAM"), client)).andExpect(status().isTooManyRequests());
        mvc.perform(body(as(stranger, post("/api/community/comments/" + UUID.randomUUID() + "/reports")),
            Map.of("reason", "SPAM"), client)).andExpect(status().isTooManyRequests());
    }

    @Test
    void 관리자는_신고를_대상별로_묶어_본다() throws Exception {
        String postId = createPost(author, "신고된 글", null);
        String content = "비밀 " + "가".repeat(300);
        String commentId = createComment(stranger, postId, content, true);
        mvc.perform(body(as(author, post("/api/community/comments/" + commentId + "/reports")),
            Map.of("reason", "ABUSE", "detail", "첫 설명"))).andExpect(status().isCreated());
        mvc.perform(body(as(member("신고"), post("/api/community/comments/" + commentId + "/reports")),
            Map.of("reason", "PERSONAL_INFO", "detail", "  "))).andExpect(status().isCreated());
        mvc.perform(body(as(member("신고"), post("/api/community/comments/" + commentId + "/reports")),
            Map.of("reason", "PERSONAL_INFO", "detail", "둘째 설명"))).andExpect(status().isCreated());

        mvc.perform(as(admin, get("/api/admin/reports")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.page").value(0))
            .andExpect(jsonPath("$.size").value(20))
            .andExpect(jsonPath("$.totalElements").isNumber())
            .andExpect(jsonPath("$.totalPages").isNumber())
            .andExpect(jsonPath("$.data[0].targetType").value("COMMENT"))
            .andExpect(jsonPath("$.data[0].targetId").value(commentId))
            .andExpect(jsonPath("$.data[0].postId").value(postId))
            .andExpect(jsonPath("$.data[0].postTitle").value("신고된 글"))
            .andExpect(jsonPath("$.data[0].excerpt").value(content.substring(0, 200)))
            .andExpect(jsonPath("$.data[0].authorNickname").value(stranger.nickname()))
            .andExpect(jsonPath("$.data[0].reportCount").value(3))
            .andExpect(jsonPath("$.data[0].reasons[0].reason").value("PERSONAL_INFO"))
            .andExpect(jsonPath("$.data[0].reasons[0].count").value(2))
            .andExpect(jsonPath("$.data[0].reasons[1].reason").value("ABUSE"))
            .andExpect(jsonPath("$.data[0].reasons[1].count").value(1))
            .andExpect(jsonPath("$.data[0].details.length()").value(2))
            .andExpect(jsonPath("$.data[0].details[0]").value("첫 설명"))
            .andExpect(jsonPath("$.data[0].details[1]").value("둘째 설명"))
            .andExpect(jsonPath("$.data[0].hidden").value(true))
            .andExpect(jsonPath("$.data[0].firstReportedAt").isString())
            .andExpect(jsonPath("$.data[0].lastReportedAt").isString());

        JsonNode open = target("OPEN", commentId);
        assertThat(open.get("resolution").isNull()).isTrue();
        assertThat(open.get("resolvedAt").isNull()).isTrue();
        assertThat(open.get("targetDeleted").asBoolean()).isFalse();

        String otherPostId = createPost(author, "더 늦게 신고된 글", null);
        report(stranger, otherPostId, "SPAM").andExpect(status().isCreated());
        mvc.perform(as(admin, get("/api/admin/reports").param("size", "1").param("page", "1")))
            .andExpect(jsonPath("$.data.length()").value(1))
            .andExpect(jsonPath("$.data[0].targetId").value(commentId));
    }

    @Test
    void 관리자_API_는_비로그인이면_401_관리자가_아니면_403() throws Exception {
        String postId = hiddenPost();
        String decision = "/api/admin/reports/POST/" + postId + "/decision";

        mvc.perform(get("/api/admin/reports")).andExpect(status().isUnauthorized());
        mvc.perform(body(post(decision), Map.of("action", "KEEP"))).andExpect(status().isUnauthorized());
        mvc.perform(as(author, get("/api/admin/reports"))).andExpect(status().isForbidden());
        mvc.perform(body(as(author, post(decision)), Map.of("action", "KEEP"))).andExpect(status().isForbidden());
        mvc.perform(get("/api/community/" + postId)).andExpect(status().isNotFound());

        mvc.perform(as(admin, get("/api/admin/reports").param("status", "DONE"))).andExpect(status().isBadRequest());
        decide("PROFILE", postId, "KEEP").andExpect(status().isBadRequest());
        decide("POST", postId, "BAN").andExpect(status().isBadRequest());
        decide("POST", createPost(author, "신고 없는 글", null), "REMOVE").andExpect(status().isNotFound());
    }

    @Test
    void 비밀_댓글은_댓글_작성자와_글_작성자와_관리자만_읽는다() throws Exception {
        String postId = createPost(author, "제목", null);
        mvc.perform(body(as(stranger, post("/api/community/" + postId + "/comments")),
                Map.of("content", "지갑 색은 파랑", "secret", true)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.data.content").value("지갑 색은 파랑"))
            .andExpect(jsonPath("$.data.secret").value(true))
            .andExpect(jsonPath("$.data.readable").value(true))
            .andExpect(jsonPath("$.data.hidden").value(false));
        createComment(stranger, postId, "열린 댓글", false);
        Account other = member("남");

        for (Account reader : List.of(stranger, author, admin)) {
            mvc.perform(as(reader, get("/api/community/" + postId + "/comments")))
                .andExpect(jsonPath("$.data[0].content").value("지갑 색은 파랑"))
                .andExpect(jsonPath("$.data[0].secret").value(true))
                .andExpect(jsonPath("$.data[0].readable").value(true));
        }
        for (Account reader : new Account[] {other, null}) {
            String response = mvc.perform(as(reader, get("/api/community/" + postId + "/comments")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].secret").value(true))
                .andExpect(jsonPath("$.data[0].readable").value(false))
                .andExpect(jsonPath("$.data[0].authorNickname").value(stranger.nickname()))
                .andExpect(jsonPath("$.data[0].createdAt").isString())
                .andExpect(jsonPath("$.data[1].content").value("열린 댓글"))
                .andExpect(jsonPath("$.data[1].secret").value(false))
                .andExpect(jsonPath("$.data[1].readable").value(true))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
            assertThat(response).doesNotContain("파랑");
            assertThat(json.readTree(response).at("/data/0").get("content").isNull()).isTrue();
        }
        mvc.perform(as(stranger, get("/api/community/me/comments")))
            .andExpect(jsonPath("$.data[1].content").value("지갑 색은 파랑"));
    }

    private Account member(String prefix) throws Exception {
        return TestAccounts.signUp(mvc, json, TestAccounts.uniqueNickname(prefix));
    }

    private String hiddenPost() throws Exception {
        String postId = createPost(author, "제목", null);
        for (int i = 0; i < 3; i++) {
            report(member("신고"), postId, "SPAM").andExpect(status().isCreated());
        }
        return postId;
    }

    private String createPost(Account account, String title, String tag) throws Exception {
        Map<String, String> request = tag == null
            ? Map.of("title", title, "content", "내용") : Map.of("title", title, "content", "내용", "tag", tag);
        return createdId(mvc.perform(body(as(account, post("/api/community")), request)));
    }

    private String createComment(Account account, String postId, String content, boolean secret) throws Exception {
        return createdId(mvc.perform(body(as(account, post("/api/community/" + postId + "/comments")),
            Map.of("content", content, "secret", secret))));
    }

    private String createdId(ResultActions result) throws Exception {
        return json(result.andExpect(status().isCreated())).at("/data/id").asText();
    }

    private ResultActions report(Account account, String postId, String reason) throws Exception {
        return mvc.perform(body(as(account, post("/api/community/" + postId + "/reports")), Map.of("reason", reason)));
    }

    private ResultActions reportComment(Account account, String commentId) throws Exception {
        return mvc.perform(body(as(account, post("/api/community/comments/" + commentId + "/reports")),
            Map.of("reason", "ABUSE")));
    }

    private ResultActions decide(String type, String id, String action) throws Exception {
        return mvc.perform(body(as(admin, post("/api/admin/reports/" + type + "/" + id + "/decision")),
            Map.of("action", action)));
    }

    /** 관리자 신고 목록에서 이 대상의 항목. 없으면 null. */
    private JsonNode target(String status, String targetId) throws Exception {
        for (JsonNode item : json(mvc.perform(as(admin, get("/api/admin/reports").param("status", status).param("size", "100"))))
                .get("data")) {
            if (item.get("targetId").asText().equals(targetId)) {
                return item;
            }
        }
        return null;
    }

    /** 누구나 보는 목록 네 가지(전체, 태그, 최근, 검색)에 나온 글 ID. */
    private List<List<String>> publicListings(String word) throws Exception {
        List<List<String>> listings = new ArrayList<>();
        for (MockHttpServletRequestBuilder request : List.of(
                get("/api/community").param("size", "100"),
                get("/api/community").param("tag", word),
                get("/api/community/recent").param("limit", "100"),
                get("/api/community/search").param("keyword", word))) {
            List<String> ids = new ArrayList<>();
            json(mvc.perform(request).andExpect(status().isOk())).get("data").forEach(p -> ids.add(p.get("id").asText()));
            listings.add(ids);
        }
        return listings;
    }

    private List<String> commentContents(Account viewer, String postId) throws Exception {
        List<String> contents = new ArrayList<>();
        json(mvc.perform(as(viewer, get("/api/community/" + postId + "/comments")))).get("data")
            .forEach(c -> contents.add(c.get("content").asText()));
        return contents;
    }

    private JsonNode json(ResultActions result) throws Exception {
        return json.readTree(result.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    /** account 가 null 이면 로그인하지 않은 요청이다. */
    private static MockHttpServletRequestBuilder as(Account account, MockHttpServletRequestBuilder request) {
        return account == null ? request : request.header("Authorization", account.bearer());
    }

    /** 신고의 IP별 요청 수 제한에 걸리지 않게 요청마다 다른 클라이언트 IP 를 쓴다. */
    private MockHttpServletRequestBuilder body(MockHttpServletRequestBuilder request, Map<String, ?> body) throws Exception {
        int client = CLIENT.incrementAndGet();
        return body(request, body, "10.1." + (client / 250) + "." + (client % 250));
    }

    private MockHttpServletRequestBuilder body(MockHttpServletRequestBuilder request, Map<String, ?> body, String client)
        throws Exception {
        return request.contentType(MediaType.APPLICATION_JSON).header("X-Forwarded-For", client)
            .content(json.writeValueAsString(body));
    }
}
