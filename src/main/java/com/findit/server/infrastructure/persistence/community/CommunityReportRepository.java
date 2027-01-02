package com.findit.server.infrastructure.persistence.community;

import com.findit.server.application.community.dto.ReportedTargetResponse;
import com.findit.server.application.community.dto.ReportedTargetResponse.ReasonCount;
import com.findit.server.domain.community.ReportDecision;
import com.findit.server.domain.community.ReportReason;
import com.findit.server.domain.community.ReportStatus;
import com.findit.server.domain.community.ReportTarget;
import java.sql.Array;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** 신고(community_report)와, 신고 때문에 바뀌는 글·댓글의 hidden_at. hidden_at 은 여기서만 쓴다. */
@Repository
@RequiredArgsConstructor
public class CommunityReportRepository {

    private final JdbcTemplate jdbc;

    /** 신고를 남긴다. 이 사람이 이미 신고한 대상이면 아무것도 하지 않고 false 를 준다. */
    public boolean add(ReportTarget target, String reporterId, ReportReason reason, String detail, LocalDateTime at) {
        return jdbc.update("""
                INSERT INTO community_report (id, target_type, target_id, post_id, reporter_id, reason, detail, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (target_type, target_id, reporter_id) DO NOTHING
                """,
            UUID.randomUUID().toString(), target.type().name(), target.id(), target.postId(), reporterId,
            reason.name(), detail, at) == 1;
    }

    /** 판정되지 않은 신고 수. 한 사람은 한 대상에 한 번만 신고하므로 사람 수와 같다. */
    public int countOpen(ReportTarget target) {
        return jdbc.queryForObject("SELECT count(*) FROM community_report "
                + "WHERE target_type = ? AND target_id = ? AND resolved_at IS NULL",
            Integer.class, target.type().name(), target.id());
    }

    /** 대상의 모든 신고에 같은 판정과 시각을 적는다. 신고가 하나도 없으면 false 를 준다. */
    public boolean resolve(ReportTarget target, ReportDecision decision, LocalDateTime at) {
        return jdbc.update("UPDATE community_report SET resolved_at = ?, resolution = ? "
            + "WHERE target_type = ? AND target_id = ?", at, decision.name(), target.type().name(), target.id()) > 0;
    }

    /** 판정되지 않은 신고를 지운다. 글이면 그 글의 댓글에, 댓글이면 그 답글에 들어온 신고도 지운다. */
    public void discardOpen(ReportTarget target) {
        switch (target.type()) {
            case POST -> jdbc.update("DELETE FROM community_report WHERE resolved_at IS NULL AND post_id = ?", target.id());
            case COMMENT -> jdbc.update("DELETE FROM community_report WHERE resolved_at IS NULL "
                + "AND target_id IN (SELECT id FROM community_comment WHERE id = ? OR parent_id = ?)", target.id(), target.id());
        }
    }

    public void hide(ReportTarget target, LocalDateTime at) {
        jdbc.update("UPDATE " + table(target) + " SET hidden_at = ? WHERE id = ? AND hidden_at IS NULL", at, target.id());
    }

    public void unhide(ReportTarget target) {
        jdbc.update("UPDATE " + table(target) + " SET hidden_at = NULL WHERE id = ?", target.id());
    }

    /** 신고를 대상별로 묶어 최근에 신고된 것부터 준다. */
    public Page<ReportedTargetResponse> findTargets(ReportStatus status, Pageable pageable) {
        String condition = switch (status) {
            case OPEN -> "resolved_at IS NULL";
            case RESOLVED -> "resolved_at IS NOT NULL";
        };
        List<ReportedTargetResponse> targets = jdbc.query("""
                SELECT r.*, p.title,
                       left(CASE r.target_type WHEN 'POST' THEN p.content ELSE c.content END, 200) AS excerpt,
                       CASE r.target_type WHEN 'POST' THEN p.author_nickname ELSE c.author_nickname END AS author_nickname,
                       CASE r.target_type WHEN 'POST' THEN p.hidden_at ELSE c.hidden_at END IS NOT NULL AS hidden,
                       CASE r.target_type WHEN 'POST' THEN p.id ELSE c.id END IS NULL AS target_deleted
                FROM (
                    SELECT target_type, target_id, post_id,
                           count(*) AS report_count, min(created_at) AS first_at, max(created_at) AS last_at,
                           max(resolution) AS resolution, max(resolved_at) AS resolved_at,
                           array_agg(reason) AS reasons,
                           array_agg(detail ORDER BY created_at) FILTER (WHERE detail IS NOT NULL) AS details
                    FROM community_report
                    WHERE %s
                    GROUP BY target_type, target_id, post_id
                    ORDER BY last_at DESC, target_id
                    LIMIT ? OFFSET ?
                ) r
                LEFT JOIN community p ON p.id = r.post_id
                LEFT JOIN community_comment c ON r.target_type = 'COMMENT' AND c.id = r.target_id
                ORDER BY r.last_at DESC, r.target_id
                """.formatted(condition),
            CommunityReportRepository::toResponse, pageable.getPageSize(), pageable.getOffset());
        long total = jdbc.queryForObject("SELECT count(*) FROM (SELECT DISTINCT target_type, target_id "
            + "FROM community_report WHERE " + condition + ") t", Long.class);
        return new PageImpl<>(targets, pageable, total);
    }

    private static ReportedTargetResponse toResponse(ResultSet rs, int rowNum) throws SQLException {
        String title = rs.getString("title");
        String resolution = rs.getString("resolution");
        return new ReportedTargetResponse(
            ReportTarget.Type.valueOf(rs.getString("target_type")),
            rs.getString("target_id"),
            rs.getString("post_id"),
            title == null ? "(삭제된 글)" : title,
            rs.getString("excerpt"),
            rs.getString("author_nickname"),
            rs.getInt("report_count"),
            countByReason(strings(rs.getArray("reasons"))),
            strings(rs.getArray("details")),
            rs.getBoolean("hidden"),
            rs.getObject("first_at", LocalDateTime.class),
            rs.getObject("last_at", LocalDateTime.class),
            resolution == null ? null : ReportDecision.valueOf(resolution),
            rs.getObject("resolved_at", LocalDateTime.class),
            rs.getBoolean("target_deleted"));
    }

    private static List<ReasonCount> countByReason(List<String> reasons) {
        return reasons.stream()
            .collect(Collectors.groupingBy(ReportReason::valueOf, TreeMap::new, Collectors.counting()))
            .entrySet().stream()
            .map(entry -> new ReasonCount(entry.getKey(), entry.getValue()))
            .sorted(Comparator.comparingLong(ReasonCount::count).reversed())
            .toList();
    }

    private static List<String> strings(Array array) throws SQLException {
        return array == null ? List.of() : Arrays.asList((String[]) array.getArray());
    }

    private static String table(ReportTarget target) {
        return switch (target.type()) {
            case POST -> "community";
            case COMMENT -> "community_comment";
        };
    }
}
