package com.findit.server.presentation.lostitem;

import com.findit.server.application.common.ApiResponse;
import com.findit.server.application.founditem.SimilarFoundItemService;
import com.findit.server.application.founditem.dto.SimilarFoundItemDto;
import com.findit.server.domain.founditem.SimilarFoundItems;
import io.micrometer.core.annotation.Timed;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/lost-items")
@RequiredArgsConstructor
@Tag(name = "Lost Items", description = "분실물 관리 API")
@Validated
@Timed(value = "api.lost_items", description = "Lost items API timer")
public class SimilarFoundItemController {

    private final SimilarFoundItemService similarFoundItemService;

    @GetMapping("/{atcId}/similar-found")
    @Operation(summary = "분실물과 닮은 습득물 조회",
        description = "분실일 이후에 습득한 물건을 분류, 색, 상표·모델이 닮은 순서로 조회합니다. totalElements 는 닮은 물건 전체 건수입니다.")
    @ApiResponses(value = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "조회 성공"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "분실물을 찾을 수 없음"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "500", description = "서버 오류")
    })
    public ResponseEntity<ApiResponse<List<SimilarFoundItemDto>>> getSimilarFoundItems(
            @Parameter(description = "분실물 관리 ID", required = true) @PathVariable String atcId,
            @Parameter(description = "가져올 개수") @RequestParam(defaultValue = "6") @Min(1) @Max(24) int size) {
        SimilarFoundItems.Ranking ranking = similarFoundItemService.findSimilarTo(atcId, size);
        ApiResponse<List<SimilarFoundItemDto>> response = ApiResponse.success(
            ranking.matches().stream().map(SimilarFoundItemDto::from).toList());
        response.setTotalElements(ranking.total());
        return ResponseEntity.ok(response);
    }
}
