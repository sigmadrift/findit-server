package com.findit.server.application.founditem.dto;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import com.findit.server.domain.founditem.SimilarFoundItems;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "분실물과 닮은 습득물 DTO. 습득물 목록의 필드에 닮은 까닭을 더한다")
public record SimilarFoundItemDto(
    @JsonUnwrapped
    FoundItemDto item,

    @Schema(description = "닮은 까닭. 분류(소분류가 같음), 색, 맞은 낱말 순서", example = "[\"분류\", \"색\", \"빈폴\"]")
    List<String> reasons
) {

    public static SimilarFoundItemDto from(SimilarFoundItems.Match match) {
        return new SimilarFoundItemDto(FoundItemDto.fromEntity(match.item()), match.reasons());
    }
}
