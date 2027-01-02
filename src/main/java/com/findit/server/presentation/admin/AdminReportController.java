package com.findit.server.presentation.admin;

import com.findit.server.application.common.ApiResponse;
import com.findit.server.application.community.CommunityReportService;
import com.findit.server.application.community.dto.ReportDecisionRequest;
import com.findit.server.application.community.dto.ReportedTargetResponse;
import com.findit.server.domain.community.ReportStatus;
import com.findit.server.domain.community.ReportTarget;
import com.findit.server.domain.user.Viewer;
import io.micrometer.core.annotation.Timed;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/reports")
@RequiredArgsConstructor
@Tag(name = "Admin", description = "관리자 API. 비로그인은 401, 관리자가 아니면 403 입니다.")
@Validated
@Timed(value = "api.admin", description = "Admin API timer")
public class AdminReportController {

    private final CommunityReportService reportService;

    @GetMapping
    @Operation(summary = "신고 목록", description = "신고를 글·댓글별로 묶어 최근에 신고된 것부터 조회합니다.")
    public ResponseEntity<ApiResponse<List<ReportedTargetResponse>>> list(
            Viewer viewer,
            @RequestParam(defaultValue = "OPEN") ReportStatus status,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return ResponseEntity.ok(ApiResponse.page(reportService.list(viewer, status, page, size)));
    }

    @PostMapping("/{targetType}/{targetId}/decision")
    @Operation(summary = "신고 판정",
        description = "KEEP 은 숨김을 풀고 신고를 판정 완료로 바꿉니다. REMOVE 는 글이나 댓글을 지웁니다.")
    public ResponseEntity<ApiResponse<Void>> decide(
            Viewer viewer,
            @PathVariable ReportTarget.Type targetType,
            @PathVariable String targetId,
            @RequestBody @Valid ReportDecisionRequest request) {
        reportService.decide(viewer, targetType, targetId, request.action());
        return ResponseEntity.ok(ApiResponse.success("판정했습니다.", null));
    }
}
