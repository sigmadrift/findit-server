package com.findit.server.presentation.founditem;

import com.findit.server.domain.search.ItemSearch;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import com.findit.server.application.founditem.dto.FoundItemDto;
import com.findit.server.application.common.ApiResponse;
import com.findit.server.application.founditem.FoundItemApplicationService;
import io.micrometer.core.annotation.Timed;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import java.util.List;

@RestController
@RequestMapping("/api/found-items")
@RequiredArgsConstructor
@Tag(name = "Found Items", description = "습득물 API")
@Validated
@Timed(value = "api.found_items", description = "Found items API timer")
public class FoundItemController {

    private final FoundItemApplicationService foundItemService;
    
    @GetMapping
    @Operation(summary = "습득물 목록 조회", description = "습득물 목록을 조회합니다. 분류와 보관 장소로 좁힐 수 있습니다.")
    @ApiResponses(value = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "조회 성공", content = @Content(schema = @Schema(implementation = ApiResponse.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "500", description = "서버 오류")
    })
    public ResponseEntity<ApiResponse<List<FoundItemDto>>> getAllFoundItems(
            @Parameter(description = "대분류(지갑) 또는 전체 분류 이름(지갑 > 남성용 지갑)", required = false) @RequestParam(required = false) String category,
            @Parameter(description = "보관 장소 이름. 정확히 같은 것만", required = false) @RequestParam(required = false) String place,
            @Parameter(description = "페이지 번호", required = false) @RequestParam(defaultValue = "0") @Min(0) int page,
            @Parameter(description = "페이지 크기", required = false) @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        Page<FoundItemDto> foundItemsPage = foundItemService.search(
            ItemSearch.of(null, category, null, null).inPlace(place), page, size);
        return ResponseEntity.ok(ApiResponse.page(foundItemsPage));
    }
    
    @GetMapping("/{atcId}")
    @Operation(summary = "습득물 상세 조회", description = "특정 atcId로 습득물 상세 정보를 조회합니다.")
    @ApiResponses(value = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "조회 성공", content = @Content(schema = @Schema(implementation = ApiResponse.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "습득물을 찾을 수 없음"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "500", description = "서버 오류")
    })
    public ResponseEntity<ApiResponse<FoundItemDto>> getFoundItemByAtcId(
            @Parameter(description = "습득물 관리 ID (ATC_ID)", required = true) @PathVariable String atcId) {
        FoundItemDto foundItem = foundItemService.getFoundItemByAtcId(atcId);
        return ResponseEntity.ok(ApiResponse.success(foundItem));
    }
    
    @GetMapping("/search")
    @Operation(summary = "키워드 검색", description = "키워드로 습득물을 검색합니다.")
    @ApiResponses(value = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "조회 성공", content = @Content(schema = @Schema(implementation = ApiResponse.class))),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "500", description = "서버 오류")
    })
    public ResponseEntity<ApiResponse<List<FoundItemDto>>> searchByKeyword(
            @Parameter(description = "키워드", required = true) @RequestParam @NotBlank String keyword,
            @Parameter(description = "대분류(지갑) 또는 전체 분류 이름(지갑 > 남성용 지갑)", required = false) @RequestParam(required = false) String category,
            @Parameter(description = "보관 장소 이름. 정확히 같은 것만", required = false) @RequestParam(required = false) String place,
            @Parameter(description = "이 날짜부터(yyyy-MM-dd)", required = false) @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @Parameter(description = "이 날짜까지(yyyy-MM-dd)", required = false) @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @Parameter(description = "페이지 번호", required = false) @RequestParam(defaultValue = "0") @Min(0) int page,
            @Parameter(description = "페이지 크기", required = false) @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        
        Page<FoundItemDto> foundItemsPage = foundItemService.search(
            ItemSearch.of(keyword, category, from, to).inPlace(place), page, size);
        return ResponseEntity.ok(ApiResponse.page(foundItemsPage));
    }
}
