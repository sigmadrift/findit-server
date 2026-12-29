package com.findit.server.infrastructure.persistence.collection;

import com.findit.server.application.collection.ItemKind;
import com.findit.server.application.collection.SyncDay;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class SyncDayRepository {

    /** (source, kind)별 마지막 성공·실패 시각. 행이 없으면 둘 다 null. */
    public record LastRuns(Instant lastDoneAt, Instant lastFailedAt) {
    }

    private final JdbcTemplate jdbcTemplate;

    public SyncDayRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void record(SyncDay day) {
        jdbcTemplate.update("""
                INSERT INTO sync_day (source, kind, ymd, total_count, fetched, status, finished_at)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (source, kind, ymd) DO UPDATE SET
                  total_count = EXCLUDED.total_count,
                  fetched     = EXCLUDED.fetched,
                  status      = EXCLUDED.status,
                  finished_at = EXCLUDED.finished_at
                """,
            day.source(), day.kind().code(), day.ymd(), day.totalCount(), day.fetched(),
            day.status().code(), Timestamp.from(day.finishedAt()));
    }

    public Optional<SyncDay> find(String source, ItemKind kind, LocalDate ymd) {
        List<SyncDay> rows = jdbcTemplate.query(
            "SELECT * FROM sync_day WHERE source = ? AND kind = ? AND ymd = ?",
            (rs, i) -> new SyncDay(
                rs.getString("source"),
                ItemKind.fromCode(rs.getString("kind")),
                rs.getObject("ymd", LocalDate.class),
                (Integer) rs.getObject("total_count"),
                rs.getInt("fetched"),
                SyncDay.Status.fromCode(rs.getString("status")),
                rs.getTimestamp("finished_at").toInstant()),
            source, kind.code(), ymd);
        return rows.stream().findFirst();
    }

    /** 이 (source, kind)가 하루라도 끝까지 받은 적이 있는지. */
    public boolean hasDone(String source, ItemKind kind) {
        return Boolean.TRUE.equals(jdbcTemplate.queryForObject(
            "SELECT EXISTS (SELECT 1 FROM sync_day WHERE source = ? AND kind = ? AND status = 'done')",
            Boolean.class, source, kind.code()));
    }

    /** 이 (source, kind)가 끝까지 받은 날짜. {@code from}과 {@code to}를 포함한다. */
    public Set<LocalDate> doneDays(String source, ItemKind kind, LocalDate from, LocalDate to) {
        return new HashSet<>(jdbcTemplate.query(
            "SELECT ymd FROM sync_day WHERE source = ? AND kind = ? AND status = 'done' AND ymd BETWEEN ? AND ?",
            (rs, i) -> rs.getObject("ymd", LocalDate.class),
            source, kind.code(), from, to));
    }

    /** 키는 "source/kind". */
    public Map<String, LastRuns> lastRuns() {
        Map<String, LastRuns> result = new HashMap<>();
        jdbcTemplate.query("""
                SELECT source, kind,
                       MAX(finished_at) FILTER (WHERE status = 'done')   AS last_done,
                       MAX(finished_at) FILTER (WHERE status = 'failed') AS last_failed
                FROM sync_day GROUP BY source, kind
                """,
            rs -> {
                result.put(rs.getString("source") + "/" + rs.getString("kind"),
                    new LastRuns(toInstant(rs.getTimestamp("last_done")), toInstant(rs.getTimestamp("last_failed"))));
            });
        return result;
    }

    private static Instant toInstant(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant();
    }
}
