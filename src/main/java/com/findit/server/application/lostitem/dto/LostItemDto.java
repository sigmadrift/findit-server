package com.findit.server.application.lostitem.dto;

import com.findit.server.domain.lostitem.LostItem;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "분실물 정보 DTO")
public record LostItemDto(
    @Schema(description = "분실물 관리 ID (경찰청 ATC_ID)", example = "L2024052512345")
    String atcId,

    @Schema(description = "물품분류", example = "휴대폰", required = true)
    String prdtClNm,

    @Schema(description = "분실장소", example = "서울시 강남구 스타벅스", required = true)
    String lstPlace,

    @Schema(description = "분실일자", example = "2025-05-20", required = true)
    String lstYmd,

    @Schema(description = "경찰청 API 결과 순번", example = "1")
    String rnum,

    @Schema(description = "분실물품명. 신고 내용(lstSbjt)은 신고자가 쓴 개인정보가 섞일 수 있어 내지 않는다.", example = "마뗑킴 지갑")
    String lstPrdtNm
) {

    public static LostItemDto fromEntity(LostItem lostItem) {
        if (lostItem == null) {
            return null;
        }
        return new LostItemDto(
            lostItem.getAtcId(),
            lostItem.getPrdtClNm(),
            lostItem.getLstPlace(),
            lostItem.getLstYmd(),
            lostItem.getRnum(),
            lostItem.getLstPrdtNm()
        );
    }
}
