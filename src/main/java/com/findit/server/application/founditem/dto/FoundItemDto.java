package com.findit.server.application.founditem.dto;

import com.findit.server.domain.founditem.FoundItem;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "습득물 정보 DTO")
public record FoundItemDto(
    @Schema(description = "습득물 관리 ID (경찰청 ATC_ID)", example = "F2024052567890")
    String atcId,

    @Schema(description = "습득물품명", example = "갈색 가죽 지갑", required = true)
    String fdPrdtNm,

    @Schema(description = "물품분류명", example = "지갑", required = true)
    String prdtClNm,

    @Schema(description = "보관장소", example = "서울 지하철 2호선 시청역", required = true)
    String depPlace,

    @Schema(description = "습득일자 (YYYY-MM-DD 형식 또는 YYYYMMDD)", example = "2025-05-20")
    String fdYmd,

    @Schema(description = "습득물제목", example = "주인 찾아주세요, 갈색 지갑 습득")
    String fdSbjt,

    @Schema(description = "색상", example = "갈색")
    String clrNm,

    @Schema(description = "습득순번 (경찰청 API)", example = "1")
    String fdSn,

    @Schema(description = "이미지 경로", example = "https://example.com/image.jpg")
    String fdFilePathImg
) {

    public static FoundItemDto fromEntity(FoundItem foundItem) {
        if (foundItem == null) {
            return null;
        }
        return new FoundItemDto(
            foundItem.getAtcId(),
            foundItem.getFdPrdtNm(),
            foundItem.getPrdtClNm(),
            foundItem.getDepPlace(),
            foundItem.getFdYmd(),
            foundItem.getFdSbjt(),
            foundItem.getClrNm(),
            foundItem.getFdSn(),
            foundItem.getFdFilePathImg()
        );
    }
}
