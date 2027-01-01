package com.findit.server.presentation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.findit.server.domain.founditem.FoundItem;
import com.findit.server.domain.founditem.FoundItemRepository;
import com.findit.server.domain.lostitem.LostItem;
import com.findit.server.domain.lostitem.LostItemRepository;
import com.findit.server.infrastructure.police.client.PoliceApiClient;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** 프론트가 보내는 요청 그대로 검색·목록 API 를 부른다. 행은 수집과 같은 upsert 경로로 넣는다. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ItemSearchApiTest {

    /** 테스트 행만 맞는 낱말. 다른 테스트가 남긴 행과 섞이지 않게 한다. */
    private static final String TOKEN = "검색확인용";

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

    @Test
    void 습득물_검색은_최신순이고_페이지가_겹치지_않게_이어지며_전체_건수가_맞다() throws Exception {
        // 수집 순서대로(오래된 것 먼저) 넣는다. 정렬이 없으면 힙 순서대로 오래된 것이 먼저 나온다.
        foundItems.upsertBatch("police-portal", List.of(
            found("F2026050100000001", "20260501", TOKEN + " 반지갑"),
            found("F2026070200000001", "20260702", TOKEN + " 카드지갑"),
            found("F2026121200000001", "20261212", TOKEN + " 장지갑"),
            found("F2026121300000001", "20261213", TOKEN + " 동전지갑"),
            found("F2026121300000002", "20261213", TOKEN + " 머니클립"),
            found("F2026121300000003", "20261213", "다른 물건")));

        List<String> seen = new ArrayList<>();
        for (int page = 0; page < 3; page++) {
            JsonNode body = getJson("/api/found-items/search", "keyword", TOKEN, "page", String.valueOf(page), "size", "2");
            assertThat(body.get("totalElements").asLong()).isEqualTo(5);
            assertThat(body.get("totalPages").asInt()).isEqualTo(3);
            body.get("data").forEach(item -> seen.add(item.get("atcId").asText()));
        }

        assertThat(seen).containsExactly(
            "F2026121300000002", "F2026121300000001", "F2026121200000001",
            "F2026070200000001", "F2026050100000001");
    }

    @Test
    void 습득물_목록도_같은_최신순이다() throws Exception {
        foundItems.upsertBatch("police-portal", List.of(
            found("F2026050100000011", "20260501", TOKEN + " 우산"),
            found("F2026121300000011", "20261213", TOKEN + " 우산")));

        JsonNode data = getJson("/api/found-items", "page", "0", "size", "100").get("data");
        List<List<String>> keys = new ArrayList<>();
        data.forEach(item -> keys.add(List.of(item.get("fdYmd").asText(), item.get("atcId").asText())));

        Comparator<List<String>> newestFirst = Comparator.<List<String>, String>comparing(k -> k.get(0))
            .thenComparing(k -> k.get(1)).reversed();
        assertThat(keys).hasSizeGreaterThanOrEqualTo(2).isSortedAccordingTo(newestFirst);
    }

    @Test
    void 퍼센트와_밑줄은_와일드카드가_아니라_글자로_찾는다() throws Exception {
        foundItems.upsertBatch("police-portal", List.of(
            found("F2026121300000021", "20261213", TOKEN + " 면 100% 손수건"),
            found("F2026121300000022", "20261213", TOKEN + " 1000원 지폐"),
            found("F2026121300000023", "20261213", TOKEN + " a_b 키링"),
            found("F2026121300000024", "20261213", TOKEN + " ab 키링")));

        assertThat(atcIds("/api/found-items/search", "keyword", "100%", "page", "0", "size", "100"))
            .containsExactly("F2026121300000021");

        long rows = jdbc.queryForObject("SELECT count(*) FROM found_items", Long.class);
        for (String literal : List.of("%", "_")) {
            long withLiteral = jdbc.queryForObject(
                "SELECT count(*) FROM found_items WHERE strpos(concat_ws(' ', fd_prdt_nm, dep_place, prdt_cl_nm, fd_sbjt), ?) > 0",
                Long.class, literal);
            JsonNode body = getJson("/api/found-items/search", "keyword", literal, "page", "0", "size", "100");

            assertThat(body.get("totalElements").asLong()).isEqualTo(withLiteral).isLessThan(rows);
        }
    }

    @Test
    void 대소문자와_앞뒤_공백은_무시한다() throws Exception {
        foundItems.upsertBatch("police-portal", List.of(
            found("F2026121300000031", "20261213", TOKEN + " AirPods Pro")));

        assertThat(atcIds("/api/found-items/search", "keyword", " airpods pro ", "page", "0", "size", "10"))
            .containsExactly("F2026121300000031");
    }

    @Test
    void 낱말이_여럿이면_순서와_떨어진_위치에_상관없이_모두_든_물품을_찾는다() throws Exception {
        foundItems.upsertBatch("police-portal", List.of(
            found("F2026121300000041", "20261213", TOKEN + " 가죽 반지갑 갈색"),
            found("F2026121300000042", "20261213", TOKEN + " 갈색 가죽 벨트"),
            found("F2026121300000043", "20261213", TOKEN + " 천 반지갑")));

        assertThat(atcIds("/api/found-items/search", "keyword", TOKEN + " 반지갑 가죽"))
            .containsExactly("F2026121300000041");
        assertThat(atcIds("/api/found-items/search", "keyword", TOKEN + " 가죽"))
            .containsExactlyInAnyOrder("F2026121300000041", "F2026121300000042");
    }

    @Test
    void 동의어로_찾아도_같은_물품이_나온다() throws Exception {
        foundItems.upsertBatch("police-portal", List.of(
            found("F2026121300000051", "20261213", TOKEN + " 삼성 핸드폰"),
            found("F2026121300000052", "20261213", TOKEN + " 휴대폰 케이스"),
            found("F2026121300000053", "20261213", TOKEN + " 블랙 우산"),
            found("F2026121300000054", "20261213", TOKEN + " AirPods 케이스")));
        lostItems.upsertBatch("police", List.of(
            lost("L2026121300000051", "20261213", TOKEN + " 스마트폰")));

        for (String word : List.of("휴대폰", "핸드폰", "스마트폰")) {
            assertThat(atcIds("/api/found-items/search", "keyword", TOKEN + " " + word)).as(word)
                .containsExactlyInAnyOrder("F2026121300000051", "F2026121300000052");
            assertThat(atcIds("/api/lost-items/search", "keyword", TOKEN + " " + word)).as(word)
                .containsExactly("L2026121300000051");
        }
        // 테스트 물품은 설명에 모두 "(검정색)" 이 붙는다. "우산" 으로 좁혀 색 동의어를 확인한다.
        assertThat(atcIds("/api/found-items/search", "keyword", TOKEN + " 우산 검은색"))
            .containsExactly("F2026121300000053");
        assertThat(atcIds("/api/found-items/search", "keyword", TOKEN + " 에어팟"))
            .containsExactly("F2026121300000054");
    }

    @Test
    void 대분류와_날짜로_좁힌다() throws Exception {
        foundItems.upsertBatch("police-portal", List.of(
            found("F2026120100000061", "20261201", TOKEN + " 장지갑"),
            found("F2026121000000061", "20261210", TOKEN + " 장지갑"),
            found("F2026122000000061", "20261220", TOKEN + " 장지갑"),
            FoundItem.builder().atcId("F2026121000000062").fdYmd("20261210").fdPrdtNm(TOKEN + " 지갑형 케이스")
                .prdtClNm("휴대폰 > 기타").depPlace("테스트경찰서").fdSbjt("보관 중").build(),
            FoundItem.builder().atcId("F2026121000000063").fdYmd("20261210").fdPrdtNm(TOKEN + " 지갑 모양 가방")
                .prdtClNm("지갑형가방 > 기타").depPlace("테스트경찰서").fdSbjt("보관 중").build()));

        assertThat(atcIds("/api/found-items/search", "keyword", TOKEN, "category", "지갑"))
            .containsExactly("F2026122000000061", "F2026121000000061", "F2026120100000061");
        assertThat(atcIds("/api/found-items/search", "keyword", TOKEN, "from", "2026-12-10", "to", "2026-12-10"))
            .containsExactlyInAnyOrder("F2026121000000061", "F2026121000000062", "F2026121000000063");
        assertThat(atcIds("/api/found-items/search", "keyword", TOKEN, "category", "지갑", "from", "2026-12-05"))
            .containsExactly("F2026122000000061", "F2026121000000061");
        assertThat(atcIds("/api/found-items/search", "keyword", TOKEN, "category", "지갑", "to", "2026-12-05"))
            .containsExactly("F2026120100000061");
    }

    @Test
    void 보관_장소는_이름이_정확히_같은_것만_거르고_검색어_없이도_쓴다() throws Exception {
        foundItems.upsertBatch("police-portal", List.of(
            foundAt("F2026121000000071", "20261210", "시험역(시험공사)", "지갑 > 기타"),
            foundAt("F2026121100000071", "20261211", "시험역(시험공사)", "휴대폰 > 아이폰"),
            foundAt("F2026121200000071", "20261212", "시험역(시험공사) 2층", "지갑 > 기타"),
            foundAt("F2026121200000072", "20261212", "시험역", "지갑 > 기타")));

        assertThat(atcIds("/api/found-items", "place", "시험역(시험공사)"))
            .containsExactly("F2026121100000071", "F2026121000000071");
        assertThat(atcIds("/api/found-items", "place", "시험역(시험공사)", "category", "지갑"))
            .containsExactly("F2026121000000071");
        assertThat(atcIds("/api/found-items/search", "keyword", TOKEN + " 아이폰", "place", "시험역(시험공사)"))
            .containsExactly("F2026121100000071");
        assertThat(atcIds("/api/found-items", "place", "없는역")).isEmpty();
    }

    @Test
    void 습득물_목록은_검색어_없이_대분류나_전체_분류_이름으로_좁힌다() throws Exception {
        foundItems.upsertBatch("police-portal", List.of(
            foundAt("F2026121000000081", "20261210", "시험역", "시험분류 > 하나"),
            foundAt("F2026121100000081", "20261211", "시험역", "시험분류 > 둘"),
            foundAt("F2026121200000081", "20261212", "시험역", "시험분류집 > 하나")));

        assertThat(atcIds("/api/found-items", "category", "시험분류"))
            .containsExactly("F2026121100000081", "F2026121000000081");
        assertThat(atcIds("/api/found-items", "category", "시험분류 > 하나"))
            .containsExactly("F2026121000000081");
    }

    @Test
    void 날짜_형식이_틀리면_400이다() throws Exception {
        mvc.perform(get("/api/found-items/search").param("keyword", "지갑").param("from", "20261210"))
            .andExpect(status().isBadRequest());
    }

    @Test
    void 빈_검색어와_공백만_있는_검색어는_400이다() throws Exception {
        for (String path : List.of("/api/found-items/search", "/api/lost-items/search")) {
            mvc.perform(get(path).param("keyword", "")).andExpect(status().isBadRequest());
            mvc.perform(get(path).param("keyword", "   ")).andExpect(status().isBadRequest());
        }
    }

    @Test
    void 분실물_검색은_최신순이고_물품명을_내되_신고_내용은_내지_않는다() throws Exception {
        lostItems.upsertBatch("police", List.of(
            lost("L2026060100000001", "20260601", TOKEN + " 마뗑킴 지갑"),
            lost("L2026121300000001", "20261213", TOKEN + " 카드지갑"),
            lost("L2026121100000001", "20261211", TOKEN + " 반지갑")));

        JsonNode first = getJson("/api/lost-items/search", "keyword", TOKEN, "page", "0", "size", "2");
        JsonNode second = getJson("/api/lost-items/search", "keyword", TOKEN, "page", "1", "size", "2");

        assertThat(first.get("totalElements").asLong()).isEqualTo(3);
        List<String> seen = new ArrayList<>();
        first.get("data").forEach(item -> seen.add(item.get("atcId").asText()));
        second.get("data").forEach(item -> seen.add(item.get("atcId").asText()));
        assertThat(seen).containsExactly("L2026121300000001", "L2026121100000001", "L2026060100000001");

        JsonNode newest = first.get("data").get(0);
        assertThat(newest.get("lstPrdtNm").asText()).isEqualTo(TOKEN + " 카드지갑");
        assertThat(newest.has("lstSbjt")).isFalse();
    }

    @Test
    void 분실물_목록과_상세도_물품명을_낸다() throws Exception {
        lostItems.upsertBatch("police", List.of(lost("L2026121300000011", "20261213", TOKEN + " 블루투스 이어폰")));

        JsonNode listed = getJson("/api/lost-items", "page", "0", "size", "10").get("data").get(0);
        JsonNode detail = getJson("/api/lost-items/L2026121300000011").get("data");

        assertThat(listed.has("lstPrdtNm")).isTrue();
        assertThat(listed.has("lstSbjt")).isFalse();
        assertThat(detail.get("lstPrdtNm").asText()).isEqualTo(TOKEN + " 블루투스 이어폰");
        assertThat(detail.has("lstSbjt")).isFalse();
    }

    private JsonNode getJson(String path, String... params) throws Exception {
        MockHttpServletRequestBuilder request = get(path);
        for (int i = 0; i < params.length; i += 2) {
            request.param(params[i], params[i + 1]);
        }
        String body = mvc.perform(request).andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return objectMapper.readTree(body);
    }

    private List<String> atcIds(String path, String... params) throws Exception {
        List<String> ids = new ArrayList<>();
        getJson(path, params).get("data").forEach(item -> ids.add(item.get("atcId").asText()));
        return ids;
    }

    private static FoundItem found(String atcId, String ymd, String name) {
        return FoundItem.builder()
            .atcId(atcId).fdYmd(ymd).fdPrdtNm(name).prdtClNm("지갑 > 기타")
            .depPlace("테스트경찰서").fdSbjt(name + "(검정색)을 습득하여 보관하고 있습니다.")
            .build();
    }

    private static FoundItem foundAt(String atcId, String ymd, String place, String category) {
        return FoundItem.builder()
            .atcId(atcId).fdYmd(ymd).fdPrdtNm(TOKEN + " 물건").prdtClNm(category).depPlace(place).build();
    }

    private static LostItem lost(String atcId, String ymd, String name) {
        return LostItem.builder()
            .atcId(atcId).lstYmd(ymd).lstPrdtNm(name).prdtClNm("지갑 > 여성용 지갑")
            .lstPlace("테스트역").lstSbjt(name + " 분실, 신고자 연락처 적음")
            .build();
    }
}
