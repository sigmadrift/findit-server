package com.findit.server.presentation.lostitem;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.findit.server.domain.founditem.FoundItem;
import com.findit.server.domain.founditem.FoundItemRepository;
import com.findit.server.domain.lostitem.LostItem;
import com.findit.server.domain.lostitem.LostItemRepository;
import com.findit.server.infrastructure.police.client.PoliceApiClient;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/** 분실물 하나와 습득물 여럿을 수집과 같은 upsert 경로로 넣고, 프론트가 보내는 요청 그대로 부른다. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class SimilarFoundItemApiTest {

    private static final String LOST_ID = "L2026120100000001";
    private static final String LOST_YMD = "20261201";
    private static final String MEN = "지갑 > 남성용 지갑";
    private static final String WOMEN = "지갑 > 여성용 지갑";
    private static final String BLACK = "블랙(검정)";
    private static final String WHITE = "화이트(흰)";

    @MockBean
    PoliceApiClient policeApiClient;

    @Autowired
    MockMvc mvc;

    @Autowired
    ObjectMapper objectMapper;

    @Autowired
    FoundItemRepository foundItems;

    @Autowired
    LostItemRepository lostItems;

    @Autowired
    JdbcTemplate jdbc;

    /** 다른 테스트가 남긴 습득물이 순위와 건수에 섞이지 않게 비운다. 이 테스트가 끝나면 되돌아간다. */
    @BeforeEach
    void clearFoundItems() {
        jdbc.update("DELETE FROM found_items");
    }

    @Test
    void 많이_닮은_순서로_까닭과_함께_준다() throws Exception {
        lost("검정색 빈폴지갑", MEN, null);
        // 덜 닮은 것일수록 최근에 습득한 것으로 넣는다. 최신순이면 순서가 뒤집힌다.
        found("brandOnly", "20261209", "빈폴 우산", "기타물품 > 기타물품", WHITE);
        found("minorOnly", "20261208", "남성지갑", MEN, WHITE);
        found("minorColor", "20261207", "남성지갑", MEN, BLACK);
        found("majorColorBrand", "20261206", "빈폴 반지갑", WOMEN, BLACK);
        found("all", "20261205", "빈폴 반지갑", MEN, BLACK);

        assertThat(reasonsById(6)).containsExactly(
            Map.entry("all", List.of("분류", "색", "빈폴")),
            Map.entry("majorColorBrand", List.of("색", "빈폴")),
            Map.entry("minorColor", List.of("분류", "색")),
            Map.entry("brandOnly", List.of("빈폴")),
            Map.entry("minorOnly", List.of("분류")));
    }

    @Test
    void 점수가_같으면_맞은_낱말이_많은_것_다음_최근_것이_앞이다() throws Exception {
        lost("갤럭시 버즈2프로", "전자기기 > 무선이어폰", null);
        found("otherModelNew", "20261209", "갤럭시 버즈", "전자기기 > 무선이어폰", WHITE);
        found("otherModelOld", "20261203", "갤럭시 버즈", "전자기기 > 무선이어폰", WHITE);
        found("sameModel", "20261202", "갤럭시 버즈2 프로", "전자기기 > 무선이어폰", WHITE);
        found("otherModelNewer", "20261209", "갤럭시버즈", "전자기기 > 무선이어폰", WHITE);

        assertThat(reasonsById(6).keySet())
            .containsExactly("sameModel", "otherModelNewer", "otherModelNew", "otherModelOld");
        assertThat(reasonsById(1).get("sameModel")).containsExactly("분류", "갤럭시", "버즈", "버즈2");
    }

    @Test
    void 색은_신고_문장에서도_읽는다() throws Exception {
        lost("지갑", MEN, "지갑(블랙(검정)색)을 분실하였습니다.");
        found("white", "20261209", "지갑", MEN, WHITE);
        found("black", "20261202", "지갑", MEN, BLACK);

        assertThat(reasonsById(6)).containsExactly(
            Map.entry("black", List.of("분류", "색")),
            Map.entry("white", List.of("분류")));
    }

    @Test
    void 습득물_색_칸이_비었거나_기타면_이름의_색을_본다() throws Exception {
        lost("파란색 이어폰", "전자기기 > 무선이어폰", null);
        found("other", "20261209", "파란 이어폰", "전자기기 > 무선이어폰", "기타");
        found("empty", "20261208", "BLUE 이어폰", "전자기기 > 무선이어폰", "");
        found("bluetooth", "20261207", "블루투스 이어폰", "전자기기 > 무선이어폰", "기타");
        found("officialWins", "20261206", "파란 줄 이어폰", "전자기기 > 무선이어폰", WHITE);

        assertThat(reasonsById(6)).containsExactly(
            Map.entry("other", List.of("분류", "색")),
            Map.entry("empty", List.of("분류", "색")),
            Map.entry("bluetooth", List.of("분류")),
            Map.entry("officialWins", List.of("분류")));
    }

    @Test
    void 다르게_부르는_같은_물건도_찾는다() throws Exception {
        lost("핸드폰", "기타물품 > 기타물품", null);
        found("synonym", "20261202", "삼성휴대폰", "휴대폰 > 삼성휴대폰", WHITE);
        found("unrelated", "20261202", "우산", "기타물품 > 기타물품", WHITE);

        assertThat(reasonsById(6)).containsExactly(Map.entry("synonym", List.of("핸드폰")));
    }

    @Test
    void 분실일보다_먼저_습득한_물건은_빼고_당일은_넣는다() throws Exception {
        lost("빈폴 지갑", MEN, null);
        found("dayBefore", "20261130", "빈폴 지갑", MEN, BLACK);
        found("sameDay", LOST_YMD, "빈폴 지갑", MEN, BLACK);

        assertThat(reasonsById(6).keySet()).containsExactly("sameDay");
    }

    @Test
    void 기타_분류끼리는_분류가_같다고_보지_않는다() throws Exception {
        lost("검정 구찌", "지갑 > 기타 지갑", null);
        found("sameOther", "20261202", "구찌", "지갑 > 기타 지갑", WHITE);
        found("sameOtherOnly", "20261202", "지갑", "지갑 > 기타 지갑", WHITE);

        assertThat(reasonsById(6)).containsExactly(Map.entry("sameOther", List.of("구찌")));

        lost("검정 구찌", "기타물품 > 기타물품", null);
        found("otherMajorColor", "20261202", "우산", "기타물품 > 기타물품", BLACK);

        assertThat(reasonsById(6)).containsExactly(Map.entry("sameOther", List.of("구찌")));
    }

    @Test
    void 대분류만_같은_물건은_내지_않고_색까지_같으면_낸다() throws Exception {
        lost("검정 지갑", MEN, null);
        found("majorOnly", "20261202", "지갑", WOMEN, WHITE);
        found("majorColor", "20261202", "지갑", WOMEN, BLACK);
        found("otherMajor", "20261202", "가방", "지갑형가방 > 가방", BLACK);

        assertThat(reasonsById(6)).containsExactly(Map.entry("majorColor", List.of("색")));
    }

    @Test
    void 닮은_것이_없으면_빈_목록과_0건이다() throws Exception {
        lost("물건", "기타물품 > 기타물품", null);
        found("any", "20261202", "물건", "기타물품 > 기타물품", BLACK);

        JsonNode body = similarFound("6");

        assertThat(body.get("data")).isEmpty();
        assertThat(body.get("totalElements").asLong()).isZero();
    }

    @Test
    void 목록과_같은_필드를_내고_totalElements_는_잘리기_전_건수다() throws Exception {
        lost("빈폴 지갑", MEN, null);
        for (int i = 1; i <= 8; i++) {
            found("item" + i, "2026120" + i, "빈폴 지갑", MEN, BLACK);
        }

        JsonNode body = similarFound(null);
        assertThat(body.get("success").asBoolean()).isTrue();
        assertThat(body.get("totalElements").asLong()).isEqualTo(8);
        assertThat(body.get("data")).hasSize(6);
        assertThat(similarFound("24").get("data")).hasSize(8);

        List<String> expected = new ArrayList<>();
        objectMapper.readTree(mvc.perform(get("/api/found-items")).andReturn().getResponse()
            .getContentAsString(StandardCharsets.UTF_8)).get("data").get(0).fieldNames().forEachRemaining(expected::add);
        expected.add("reasons");
        assertThat(body.get("data").get(0).fieldNames()).toIterable().containsExactlyInAnyOrderElementsOf(expected);
        assertThat(body.get("data").get(0).get("fdPrdtNm").asText()).isEqualTo("빈폴 지갑");
    }

    @Test
    void 없는_분실물은_404_이다() throws Exception {
        mvc.perform(get("/api/lost-items/{id}/similar-found", "L0000000000000000"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void 개수는_1부터_24까지다() throws Exception {
        lost("지갑", MEN, null);
        for (String size : List.of("0", "25", "-1", "여섯")) {
            mvc.perform(get("/api/lost-items/{id}/similar-found", LOST_ID).param("size", size))
                .andExpect(status().isBadRequest());
        }
        similarFound("1");
        similarFound("24");
    }

    private JsonNode similarFound(String size) throws Exception {
        var request = get("/api/lost-items/{id}/similar-found", LOST_ID);
        if (size != null) {
            request.param("size", size);
        }
        return objectMapper.readTree(mvc.perform(request).andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    /** 응답 순서를 지킨 atcId → reasons. */
    private Map<String, List<String>> reasonsById(int size) throws Exception {
        Map<String, List<String>> result = new LinkedHashMap<>();
        for (JsonNode item : similarFound(String.valueOf(size)).get("data")) {
            List<String> reasons = new ArrayList<>();
            item.get("reasons").forEach(reason -> reasons.add(reason.asText()));
            result.put(item.get("atcId").asText(), reasons);
        }
        return result;
    }

    private void lost(String name, String category, String subject) {
        lostItems.upsertBatch("police", List.of(LostItem.builder()
            .atcId(LOST_ID).lstYmd(LOST_YMD).lstPrdtNm(name).prdtClNm(category)
            .lstPlace("테스트역").lstSbjt(subject).build()));
    }

    private void found(String atcId, String ymd, String name, String category, String color) {
        foundItems.upsertBatch("police-portal", List.of(FoundItem.builder()
            .atcId(atcId).fdYmd(ymd).fdPrdtNm(name).prdtClNm(category).clrNm(color)
            .depPlace("테스트경찰서").fdSbjt("보관 중").build()));
    }
}
