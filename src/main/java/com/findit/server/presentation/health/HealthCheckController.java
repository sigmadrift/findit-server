package com.findit.server.presentation.health;

import com.findit.server.application.collection.SourceFeed;
import com.findit.server.application.collection.SourceRegistry;
import com.findit.server.infrastructure.persistence.collection.SyncDayRepository;
import com.findit.server.infrastructure.persistence.collection.SyncDayRepository.LastRuns;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/health")
public class HealthCheckController {

    static final Duration SYNC_STALE_AFTER = Duration.ofHours(24);

    private final JdbcTemplate jdbcTemplate;
    private final SourceRegistry sourceRegistry;
    private final SyncDayRepository syncDayRepository;

    public HealthCheckController(JdbcTemplate jdbcTemplate, SourceRegistry sourceRegistry,
                                 SyncDayRepository syncDayRepository) {
        this.jdbcTemplate = jdbcTemplate;
        this.sourceRegistry = sourceRegistry;
        this.syncDayRepository = syncDayRepository;
    }

    @GetMapping
    public ResponseEntity<Map<String, Object>> healthCheck() {
        Map<String, Object> response = new HashMap<>();
        response.put("status", "UP");
        response.put("service", "FindIt Server");
        response.put("timestamp", System.currentTimeMillis());

        try {
            // 데이터베이스 연결 확인
            Integer result = jdbcTemplate.queryForObject("SELECT 1", Integer.class);
            response.put("database", "Connected");
            response.put("database_check", result);
        } catch (Exception e) {
            response.put("database", "Disconnected");
            response.put("error", e.getMessage());
        }

        return ResponseEntity.ok(response);
    }

    /**
     * 출처·종류별 마지막 수집 성공 시각. 켜져 있는 출처 중 24시간 넘게 성공이 없는 것이 있으면 503 이다.
     * 배포 스크립트가 기다리는 /actuator/health 와 분리해 둔다(수집이 밀려도 배포는 실패하지 않는다).
     */
    @GetMapping("/sync")
    public ResponseEntity<Map<String, Object>> syncHealth() {
        Instant now = Instant.now();
        Map<String, LastRuns> lastRuns = syncDayRepository.lastRuns();
        List<Map<String, Object>> sources = new ArrayList<>();
        List<String> stale = new ArrayList<>();
        for (SourceFeed<?> feed : sourceRegistry.feeds()) {
            LastRuns runs = lastRuns.getOrDefault(feed.label(), new LastRuns(null, null));
            boolean isStale = feed.isEnabled()
                && (runs.lastDoneAt() == null || runs.lastDoneAt().isBefore(now.minus(SYNC_STALE_AFTER)));
            if (isStale) {
                stale.add(feed.label());
            }
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("source", feed.source());
            entry.put("kind", feed.kind().code());
            entry.put("enabled", feed.isEnabled());
            entry.put("lastSuccessAt", runs.lastDoneAt());
            entry.put("lastFailureAt", runs.lastFailedAt());
            entry.put("stale", isStale);
            sources.add(entry);
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", stale.isEmpty() ? "UP" : "STALE");
        body.put("staleAfterHours", SYNC_STALE_AFTER.toHours());
        body.put("stale", stale);
        body.put("sources", sources);
        return ResponseEntity.status(stale.isEmpty() ? HttpStatus.OK : HttpStatus.SERVICE_UNAVAILABLE).body(body);
    }
}
