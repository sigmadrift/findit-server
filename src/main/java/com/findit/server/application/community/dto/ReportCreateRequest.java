package com.findit.server.application.community.dto;

import com.findit.server.domain.community.ReportReason;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Schema(description = "글·댓글 신고 요청")
public record ReportCreateRequest(
    @Schema(description = "사유", required = true)
    @NotNull(message = "신고 사유는 필수입니다")
    ReportReason reason,

    @Schema(description = "자세한 내용(선택)")
    @Size(max = 300, message = "자세한 내용은 300자를 초과할 수 없습니다")
    String detail
) {

    public ReportCreateRequest {
        detail = detail == null || detail.isBlank() ? null : detail.trim();
    }
}
