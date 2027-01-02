package com.findit.server.application.community.dto;

import com.findit.server.domain.community.ReportDecision;
import com.findit.server.domain.community.ReportReason;
import com.findit.server.domain.community.ReportTarget;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import java.util.List;

@Schema(description = "신고된 글이나 댓글 하나와 그 신고들")
public record ReportedTargetResponse(
    @Schema(description = "대상 종류") ReportTarget.Type targetType,
    @Schema(description = "글 또는 댓글 ID") String targetId,
    @Schema(description = "대상이 속한 글 ID") String postId,
    @Schema(description = "글 제목. 글이 지워졌으면 \"(삭제된 글)\"") String postTitle,
    @Schema(description = "대상 내용의 앞 200자. 대상이 지워졌으면 null") String excerpt,
    @Schema(description = "대상 작성자 닉네임. 대상이 지워졌으면 null") String authorNickname,
    @Schema(description = "신고 수") int reportCount,
    @Schema(description = "사유별 신고 수. 많은 것부터") List<ReasonCount> reasons,
    @Schema(description = "신고자가 적은 내용. 먼저 들어온 것부터") List<String> details,
    @Schema(description = "숨겨졌는지") boolean hidden,
    @Schema(description = "첫 신고 시각") LocalDateTime firstReportedAt,
    @Schema(description = "마지막 신고 시각") LocalDateTime lastReportedAt,
    @Schema(description = "판정. OPEN 이면 null") ReportDecision resolution,
    @Schema(description = "판정 시각. OPEN 이면 null") LocalDateTime resolvedAt,
    @Schema(description = "대상이 지워졌는지") boolean targetDeleted
) {

    public record ReasonCount(ReportReason reason, long count) {
    }
}
