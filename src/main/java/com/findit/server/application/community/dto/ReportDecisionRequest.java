package com.findit.server.application.community.dto;

import com.findit.server.domain.community.ReportDecision;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

@Schema(description = "신고 판정 요청")
public record ReportDecisionRequest(
    @Schema(description = "KEEP 은 숨김을 풀고, REMOVE 는 대상을 지운다", required = true)
    @NotNull(message = "판정은 필수입니다")
    ReportDecision action
) {
}
