package com.findit.server.presentation.founditem;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.findit.server.domain.founditem.FoundItem;
import com.findit.server.domain.founditem.FoundItemDetail;
import com.findit.server.domain.founditem.FoundItemDetailSource;
import com.findit.server.domain.founditem.FoundItemRepository;
import com.findit.server.infrastructure.openapi.OpenApiCallException;
import com.findit.server.infrastructure.police.client.PoliceApiClient;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/** 상세 조회는 출처의 상세 정보를 처음 한 번 받아 저장하고, 하루 동안은 저장된 것으로 답한다. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class FoundItemDetailApiTest {

    private static final FoundItemDetail DETAIL =
        new FoundItemDetail("02-000-0000", "시험경찰서", "유원지", "23", "보관중", "경리계보관", "특이사항 : 없음");

    @MockBean
    PoliceApiClient policeApiClient;
    @MockBean
    FoundItemDetailSource detailSource;

    @Autowired
    MockMvc mvc;
    @Autowired
    FoundItemRepository foundItems;
    @Autowired
    JdbcTemplate jdbc;

    String atcId;

    @BeforeEach
    void saveItem() {
        atcId = "F" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        foundItems.upsertBatch("police", List.of(FoundItem.builder()
            .atcId(atcId).fdYmd("20261213").fdPrdtNm("상세확인용 지갑").prdtClNm("지갑 > 기타")
            .depPlace("시험경찰서").fdSbjt("보관 중").fdSn("2").build()));
    }

    @Test
    void 처음_열면_출처에서_받아_답하고_다시_열면_출처를_부르지_않는다() throws Exception {
        when(detailSource.fetch("police", atcId, "2")).thenReturn(Optional.of(DETAIL));

        for (int i = 0; i < 2; i++) {
            mvc.perform(get("/api/found-items/" + atcId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.fdPrdtNm").value("상세확인용 지갑"))
                .andExpect(jsonPath("$.data.detail.tel").value("02-000-0000"))
                .andExpect(jsonPath("$.data.detail.orgNm").value("시험경찰서"))
                .andExpect(jsonPath("$.data.detail.fdPlace").value("유원지"))
                .andExpect(jsonPath("$.data.detail.csteSteNm").value("보관중"))
                .andExpect(jsonPath("$.data.detail.uniq").value("특이사항 : 없음"));
        }

        verify(detailSource, times(1)).fetch(any(), any(), any());
    }

    @Test
    void 받은_지_하루가_지나면_다시_받아_보관_상태를_고친다() throws Exception {
        when(detailSource.fetch("police", atcId, "2")).thenReturn(Optional.of(DETAIL));
        mvc.perform(get("/api/found-items/" + atcId)).andExpect(status().isOk());
        jdbc.update("UPDATE found_items SET detail_fetched_at = now() - interval '25 hours' WHERE atc_id = ?", atcId);
        when(detailSource.fetch("police", atcId, "2")).thenReturn(Optional.of(
            new FoundItemDetail("02-000-0000", "시험경찰서", "유원지", "23", "수령", null, null)));

        mvc.perform(get("/api/found-items/" + atcId))
            .andExpect(jsonPath("$.data.detail.csteSteNm").value("수령"));
    }

    @Test
    void 출처_호출이_실패해도_물품은_200으로_답하고_다음에_다시_시도한다() throws Exception {
        when(detailSource.fetch("police", atcId, "2")).thenThrow(new OpenApiCallException("시간 초과"));

        mvc.perform(get("/api/found-items/" + atcId))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.fdPrdtNm").value("상세확인용 지갑"))
            .andExpect(jsonPath("$.data.detail.tel").doesNotExist());
        mvc.perform(get("/api/found-items/" + atcId)).andExpect(status().isOk());

        verify(detailSource, times(2)).fetch(any(), any(), any());
    }

    @Test
    void 하루가_지난_뒤_출처가_실패하면_전에_받은_정보로_답한다() throws Exception {
        when(detailSource.fetch("police", atcId, "2")).thenReturn(Optional.of(DETAIL));
        mvc.perform(get("/api/found-items/" + atcId)).andExpect(status().isOk());
        jdbc.update("UPDATE found_items SET detail_fetched_at = now() - interval '25 hours' WHERE atc_id = ?", atcId);
        when(detailSource.fetch("police", atcId, "2")).thenThrow(new OpenApiCallException("시간 초과"));

        mvc.perform(get("/api/found-items/" + atcId))
            .andExpect(jsonPath("$.data.detail.tel").value("02-000-0000"));
    }

    @Test
    void 수집이_같은_물품을_다시_받아도_상세_정보는_남는다() throws Exception {
        when(detailSource.fetch("police", atcId, "2")).thenReturn(Optional.of(DETAIL));
        mvc.perform(get("/api/found-items/" + atcId)).andExpect(status().isOk());

        foundItems.upsertBatch("police", List.of(FoundItem.builder()
            .atcId(atcId).fdYmd("20261213").fdPrdtNm("상세확인용 지갑").prdtClNm("지갑 > 기타")
            .depPlace("시험경찰서").fdSbjt("보관 중").fdSn("2").build()));

        mvc.perform(get("/api/found-items/" + atcId))
            .andExpect(jsonPath("$.data.detail.tel").value("02-000-0000"));
    }

    @Test
    void 목록과_검색은_출처를_부르지_않는다() throws Exception {
        mvc.perform(get("/api/found-items").param("size", "5")).andExpect(status().isOk());
        mvc.perform(get("/api/found-items/search").param("keyword", "상세확인용")).andExpect(status().isOk());

        verify(detailSource, never()).fetch(any(), any(), any());
    }

    @Test
    void 없는_물품은_404다() throws Exception {
        mvc.perform(get("/api/found-items/F0000000000000000")).andExpect(status().isNotFound());
    }
}
