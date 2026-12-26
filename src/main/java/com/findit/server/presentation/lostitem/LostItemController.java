package com.findit.server.presentation.lostitem;

import com.findit.server.domain.search.ItemSearch;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import com.findit.server.application.lostitem.dto.LostItemDto;
import com.findit.server.application.common.ApiResponse;
import com.findit.server.application.lostitem.LostItemApplicationService;
import io.micrometer.core.annotation.Timed;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import java.util.List;

@RestController
@RequestMapping("/api/lost-items")
@RequiredArgsConstructor
@Tag(name = "Lost Items", description = "분실물 관리 API")
@Validated
@Timed(value = "api.lost_items", description = "Lost items API timer")
public class LostItemController {

    private final LostItemApplicationService lostItemService;
    
    @GetMapping
    @Operation(summary = "모든 분실물 조회", description = "등록된 모든 분실물을 페이지별로 조회합니다.")
    @ApiResponses(value = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "조회 성공", content = @Content(schema = @Schema(implementation = ApiResponse.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "500", description = "서버 오류")
    })
    public ResponseEntity<ApiResponse<List<LostItemDto>>> getAllLostItems(
            @Parameter(description = "페이지 번호", required = false) @RequestParam(defaultValue = "0") @Min(0) int page,
            @Parameter(description = "페이지 크기", required = false) @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        Page<LostItemDto> lostItemsPage = lostItemService.getAllLostItems(page, size);
        return ResponseEntity.ok(ApiResponse.page(lostItemsPage));
    }

    @GetMapping(value = "/{atcId}", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "분실물 상세 조회", description = "특정 ID의 분실물 상세 정보를 조회합니다.")
    @ApiResponses(value = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "조회 성공", content = @Content(schema = @Schema(implementation = ApiResponse.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "분실물을 찾을 수 없음"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "500", description = "서버 오류")
    })
    public ResponseEntity<ApiResponse<LostItemDto>> getLostItemByAtcId(
            @Parameter(description = "분실물 관리 ID", required = true) @PathVariable String atcId) {
        LostItemDto lostItem = lostItemService.getLostItemByAtcId(atcId);
        return ResponseEntity.ok(ApiResponse.success(lostItem));
    }
    
    @GetMapping("/search")
    @Operation(summary = "키워드로 분실물 검색", description = "키워드가 포함된 분실물 목록을 검색합니다.")
    @ApiResponses(value = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "검색 성공", content = @Content(schema = @Schema(implementation = ApiResponse.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "500", description = "서버 오류")
    })
    public ResponseEntity<ApiResponse<List<LostItemDto>>> searchByKeyword(
            @Parameter(description = "검색 키워드", required = true) @RequestParam @NotBlank String keyword,
            @Parameter(description = "대분류. 예: 지갑", required = false) @RequestParam(required = false) String category,
            @Parameter(description = "이 날짜부터(yyyy-MM-dd)", required = false) @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @Parameter(description = "이 날짜까지(yyyy-MM-dd)", required = false) @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @Parameter(description = "페이지 번호 (0부터 시작)", required = false) @RequestParam(defaultValue = "0") @Min(0) int page,
            @Parameter(description = "페이지 크기", required = false) @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        Page<LostItemDto> lostItemsPage = lostItemService.search(ItemSearch.of(keyword, category, from, to), page, size);
        return ResponseEntity.ok(ApiResponse.page(lostItemsPage));
    }
}
