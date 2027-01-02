package com.findit.server.presentation.upload;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.findit.server.application.community.CommunityApplicationService;
import com.findit.server.infrastructure.storage.UploadProperties;
import com.findit.server.presentation.TestAccounts;
import com.findit.server.presentation.TestAccounts.Account;
import com.findit.server.presentation.TestImages;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;

/** 글이나 프로필이 더는 쓰지 않는 사진은 공개 주소로 열리지 않고, 그 밖의 파일은 그대로 남는다. */
@SpringBootTest(properties = {"security.api.enabled=true", "moderation.admin-emails=photo-moderator@example.com"})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PhotoCleanupApiTest {

    private static Account admin;

    @Autowired
    MockMvc mvc;
    @Autowired
    ObjectMapper json;
    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    UploadProperties uploads;
    @Autowired
    TransactionTemplate transaction;
    @Autowired
    CommunityApplicationService community;

    Account author;
    Account other;

    @BeforeEach
    void accounts() throws Exception {
        if (admin == null) {
            admin = TestAccounts.signUp(mvc, json, TestAccounts.uniqueNickname("살핌이"));
            jdbc.update("UPDATE users SET email = 'photo-moderator@example.com', email_verified_at = now() WHERE id = ?", admin.id());
        }
        author = TestAccounts.signUp(mvc, json, TestAccounts.uniqueNickname("글쓴이"));
        other = TestAccounts.signUp(mvc, json, TestAccounts.uniqueNickname("이웃"));
    }

    @Test
    void 작성자가_글을_지우면_사진이_열리지_않는다() throws Exception {
        String photo = uploadPhoto(author);
        String postId = createPost(author, List.of(photo));
        assertOpens(photo);

        deletePost(author, postId);

        assertGone(photo);
    }

    @Test
    void 관리자가_신고된_글을_지우면_사진이_열리지_않는다() throws Exception {
        String photo = uploadPhoto(author);
        String postId = createPost(author, List.of(photo));
        mvc.perform(body(other, post("/api/community/" + postId + "/reports"), Map.of("reason", "PERSONAL_INFO")))
            .andExpect(status().isCreated());

        mvc.perform(body(admin, post("/api/admin/reports/POST/" + postId + "/decision"), Map.of("action", "REMOVE")))
            .andExpect(status().isOk());

        assertGone(photo);
    }

    @Test
    void 글을_고쳐_뺀_사진만_지운다() throws Exception {
        String kept = uploadPhoto(author);
        String dropped = uploadPhoto(author);
        String postId = createPost(author, List.of(kept, dropped));

        updatePost(author, postId, List.of(kept)).andExpect(status().isOk());

        assertOpens(kept);
        assertGone(dropped);
    }

    @Test
    void 다른_글이나_아바타가_쓰는_사진은_마지막_쓰임이_없어질_때_지운다() throws Exception {
        String photo = uploadPhoto(author);
        String first = createPost(author, List.of(photo));
        String second = createPost(author, List.of(photo));
        setAvatar(author, photo).andExpect(status().isOk());

        deletePost(author, first);
        assertOpens(photo);
        deletePost(author, second);
        assertOpens(photo);
        setAvatar(author, "").andExpect(status().isOk());
        assertGone(photo);
    }

    @Test
    void 남이_올린_사진은_글과_아바타에_쓸_수_없다() throws Exception {
        String photo = uploadPhoto(author);
        String othersPost = createPost(other, List.of());

        mvc.perform(body(other, post("/api/community"), postBody(List.of(photo)))).andExpect(status().isBadRequest());
        mvc.perform(body(other, post("/api/community"), postBody(List.of("https://example.com/a.jpg\n" + photo))))
            .andExpect(status().isBadRequest());
        updatePost(other, othersPost, List.of(photo)).andExpect(status().isBadRequest());
        setAvatar(other, photo).andExpect(status().isBadRequest());

        assertOpens(photo);
    }

    /** 지금은 남의 사진 주소가 든 글을 만들 수 없지만, 그 전에 저장된 글이 있을 수 있어 표에 직접 넣는다. */
    @Test
    void 남의_사진_주소가_든_글을_지워도_그_사진은_남는다() throws Exception {
        String photo = uploadPhoto(author);
        String borrowing = createPost(other, List.of());
        putImageUrls(borrowing, photo);

        deletePost(other, borrowing);

        assertOpens(photo);
    }

    @Test
    void 남의_글이_이미_쓰고_있는_사진은_올린_사람이_글을_지워도_남는다() throws Exception {
        String photo = uploadPhoto(author);
        String authorsPost = createPost(author, List.of(photo));
        putImageUrls(createPost(other, List.of()), photo);

        deletePost(author, authorsPost);

        assertOpens(photo);
    }

    @Test
    void 업로드_주소가_아닌_문자열로는_아무_파일도_지워지지_않는다() throws Exception {
        String photo = uploadPhoto(author);
        String fileName = photo.substring(photo.lastIndexOf('/') + 1);
        Path root = Path.of(uploads.getDir()).toAbsolutePath().normalize();
        Path outside = Files.writeString(root.resolveSibling("outside-" + UUID.randomUUID() + ".jpg"), "폴더 밖");
        Path inRoot = Files.writeString(root.resolve("in-root-" + UUID.randomUUID() + ".jpg"), "폴더 바로 아래");
        String folder = "/uploads/community/" + author.id();

        String postId = createPost(author, List.of(
            "/uploads/../" + outside.getFileName(),
            folder + "/../../../" + outside.getFileName(),
            folder + "/..%2F..%2F..%2F" + outside.getFileName(),
            outside.toString(),
            outside.toUri().toString(),
            "/uploads/" + inRoot.getFileName(),
            folder,
            folder + "/",
            "https://example.com" + folder + "/" + fileName,
            "//example.com" + folder + "/" + fileName));
        deletePost(author, postId);

        assertThat(outside).exists();
        assertThat(inRoot).exists();
        assertOpens(photo);
        Files.delete(outside);
        Files.delete(inRoot);
    }

    @Test
    void 삭제가_되돌려지면_사진은_남는다() throws Exception {
        String photo = uploadPhoto(author);
        String postId = createPost(author, List.of(photo));

        transaction.executeWithoutResult(status -> {
            community.delete(author.id(), postId);
            status.setRollbackOnly();
        });

        mvc.perform(get("/api/community/" + postId)).andExpect(status().isOk());
        assertOpens(photo);
    }

    @Test
    void 파일을_못_지워도_글은_지워지고_나머지_사진도_지워진다() throws Exception {
        String stuck = uploadPhoto(author);
        String photo = uploadPhoto(author);
        String postId = createPost(author, List.of(stuck, photo));
        // 비어 있지 않은 폴더로 바꿔 두면 파일 지우기가 실패한다.
        Files.delete(file(stuck));
        Files.createDirectories(file(stuck).resolve("child"));

        deletePost(author, postId);

        mvc.perform(get("/api/community/" + postId)).andExpect(status().isNotFound());
        assertThat(file(stuck)).exists();
        assertGone(photo);
    }

    @Test
    void 아바타를_바꾸거나_프로필을_지우면_앞_아바타가_열리지_않는다() throws Exception {
        String first = upload(author, "/api/uploads/avatar");
        String second = upload(author, "/api/uploads/avatar");

        setAvatar(author, first).andExpect(status().isOk());
        mvc.perform(body(author, patch("/api/profiles/" + author.id()), Map.of("city", "서초구"))).andExpect(status().isOk());
        assertOpens(first);
        setAvatar(author, second).andExpect(status().isOk());
        assertGone(first);
        assertOpens(second);
        mvc.perform(delete("/api/profiles/" + author.id()).header("Authorization", author.bearer())).andExpect(status().isOk());
        assertGone(second);
    }

    private void assertOpens(String url) throws Exception {
        mvc.perform(get(url)).andExpect(status().isOk());
    }

    private void assertGone(String url) throws Exception {
        mvc.perform(get(url)).andExpect(status().isNotFound());
        assertThat(file(url)).doesNotExist();
    }

    private Path file(String url) {
        return Path.of(uploads.getDir()).resolve(url.substring("/uploads/".length()));
    }

    private String uploadPhoto(Account account) throws Exception {
        return upload(account, "/api/uploads/image");
    }

    private String upload(Account account, String path) throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "photo.png", "image/png", TestImages.png());
        return created(mvc.perform(multipart(path).file(file).header("Authorization", account.bearer())), "/data/url");
    }

    private String createPost(Account account, List<String> imageUrls) throws Exception {
        return created(mvc.perform(body(account, post("/api/community"), postBody(imageUrls))), "/data/id");
    }

    private ResultActions updatePost(Account account, String postId, List<String> imageUrls) throws Exception {
        return mvc.perform(body(account, put("/api/community/" + postId), postBody(imageUrls)));
    }

    private void deletePost(Account account, String postId) throws Exception {
        mvc.perform(delete("/api/community/" + postId).header("Authorization", account.bearer())).andExpect(status().isOk());
    }

    private ResultActions setAvatar(Account account, String url) throws Exception {
        return mvc.perform(body(account, patch("/api/profiles/" + account.id()), Map.of("avatarUrl", url)));
    }

    private void putImageUrls(String postId, String url) {
        jdbc.update("UPDATE community SET image_urls = ? WHERE id = ?", "https://example.com/a.jpg\n" + url, postId);
    }

    private static Map<String, Object> postBody(List<String> imageUrls) {
        return Map.of("title", "우산 주인 찾아요", "content", "버스에서", "imageUrls", imageUrls);
    }

    private String created(ResultActions result, String pointer) throws Exception {
        return json.readTree(result.andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8)).at(pointer).asText();
    }

    private MockHttpServletRequestBuilder body(Account account, MockHttpServletRequestBuilder request, Map<String, ?> body)
        throws Exception {
        return request.header("Authorization", account.bearer()).contentType(MediaType.APPLICATION_JSON)
            .content(json.writeValueAsString(body));
    }
}
