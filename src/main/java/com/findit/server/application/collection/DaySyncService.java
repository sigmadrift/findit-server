package com.findit.server.application.collection;

import com.findit.server.application.collection.SyncDay.Status;
import com.findit.server.infrastructure.persistence.collection.SyncDayRepository;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * 출처 표의 모든 줄을 날짜 단위로 수집한다. 날짜 반복, 페이지 반복, 재시도, sync_day 기록을 맡는다.
 *
 * <p>하루치는 받은 건수가 totalCount 에 닿을 때까지 받고, 페이지마다 커밋한다. 페이지가 없는 출처는 첫 페이지에 전부를 준다.
 * 출처가 더는 보관하지 않는다고 알려 온 물품({@link DayPage#goneIds()})은 그 출처로 저장된 행이면 지운다.
 * 받은 건수가 totalCount 와 같으면 done, 아니면 failed 다. failed 인 날짜는 다음 실행이 처음부터 다시 받는다.
 * 한 출처·한 날짜의 실패는 그 날짜에서 끝나고 다른 날짜와 출처로 넘어가지 않는다.</p>
 *
 * <p>한 번도 성공한 적 없는 출처의 첫 실행은 과거 물품을 채우는 것이다. 그 물품으로는 후처리(알림)를 하지 않는다.
 * 하지 않으면 출처를 붙이는 순간 며칠 치 물품이 한꺼번에 알림으로 나간다.</p>
 */
@Service
public class DaySyncService {

    public static final int PAGE_SIZE = 100;
    static final int MAX_PAGES = 300;
    static final int MAX_ATTEMPTS = 3;

    private static final Logger log = LoggerFactory.getLogger(DaySyncService.class);

    private final SourceRegistry registry;
    private final SyncDayRepository syncDays;
    private final Duration retryBackoff;

    public DaySyncService(SourceRegistry registry, SyncDayRepository syncDays,
                          @Value("${collection.retry-backoff-ms:1000}") long retryBackoffMillis) {
        this.registry = registry;
        this.syncDays = syncDays;
        this.retryBackoff = Duration.ofMillis(retryBackoffMillis);
    }

    /** 두 실행이 겹치면 같은 날짜를 동시에 쓰게 되므로 한 번에 하나만 돈다. */
    public synchronized void sync(List<LocalDate> days) {
        log.info("[수집] 시작: 날짜 {}개 {}", days.size(), days);
        for (SourceFeed<?> feed : registry.feeds()) {
            if (!feed.isEnabled()) {
                log.info("[수집] {} 꺼짐, 건너뜀", feed.label());
                continue;
            }
            boolean backfill = !syncDays.hasDone(feed.source(), feed.kind());
            if (backfill) {
                log.info("[수집] {} 첫 수집: 이번 실행의 물품은 알림 대상에서 뺀다", feed.label());
            }
            for (LocalDate day : days) {
                try {
                    syncDay(feed, day, backfill);
                } catch (RuntimeException e) {
                    log.error("[수집] {} {} 결과 기록 실패: {}", feed.label(), day, e.getMessage(), e);
                }
            }
        }
        log.info("[수집] 끝");
    }

    private <T> void syncDay(SourceFeed<T> feed, LocalDate day, boolean backfill) {
        long startedAt = System.nanoTime();
        DayRun run = new DayRun();
        List<T> newItems = new ArrayList<>();
        String failure = null;
        try {
            int page = 0;
            DayPage<T> current;
            do {
                page++;
                current = fetchWithRetry(feed, day, page, run);
                run.totalCount = current.totalCount();
                run.fetched += current.received();
                newItems.addAll(feed.sink().save(feed.source(), current.items()));
                run.saved += current.items().size();
                run.removed += feed.sink().removeGone(feed.source(), current.goneIds());
            } while (current.received() > 0 && run.fetched < current.totalCount() && page < MAX_PAGES);
            if (run.fetched != run.totalCount) {
                failure = "받은 건수 " + run.fetched + " != totalCount " + run.totalCount + " (" + page + "페이지에서 멈춤)";
            }
        } catch (RuntimeException e) {
            failure = e.getMessage();
        }

        Status status = failure == null ? Status.DONE : Status.FAILED;
        syncDays.record(new SyncDay(feed.source(), feed.kind(), day, run.totalCount, run.fetched, status, Instant.now()));
        long millis = Duration.ofNanos(System.nanoTime() - startedAt).toMillis();
        if (failure == null) {
            log.info("[수집] {} {}: done {}/{}건, 저장 {}건(신규 {}건), 지움 {}건, 호출 {}회, {}ms",
                feed.label(), day, run.fetched, run.totalCount, run.saved, newItems.size(), run.removed, run.calls, millis);
        } else {
            log.warn("[수집] {} {}: failed {}/{}건, 저장 {}건(신규 {}건), 지움 {}건, 호출 {}회, {}ms, 사유: {}",
                feed.label(), day, run.fetched, run.totalCount, run.saved, newItems.size(), run.removed, run.calls, millis, failure);
        }

        if (!backfill && !newItems.isEmpty()) {
            try {
                feed.sink().afterDay(newItems);
            } catch (RuntimeException e) {
                log.error("[수집] {} {}: 신규 {}건 후처리 실패: {}", feed.label(), day, newItems.size(), e.getMessage(), e);
            }
        }
    }

    private <T> DayPage<T> fetchWithRetry(SourceFeed<T> feed, LocalDate day, int page, DayRun run) {
        for (int attempt = 1; ; attempt++) {
            run.calls++;
            try {
                return feed.fetcher().fetchDay(day, page, PAGE_SIZE);
            } catch (ItemSourceRejectedException e) {
                throw e;
            } catch (RuntimeException e) {
                if (attempt >= MAX_ATTEMPTS) {
                    throw e;
                }
                log.warn("[수집] {} {} {}페이지 {}번째 시도 실패, 다시 시도: {}", feed.label(), day, page, attempt, e.getMessage());
                sleep(retryBackoff.multipliedBy(attempt));
            }
        }
    }

    private static void sleep(Duration duration) {
        try {
            Thread.sleep(duration.toMillis());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("재시도 대기 중 인터럽트", e);
        }
    }

    /** 하루치 수집 중에 쌓이는 숫자. */
    private static final class DayRun {
        private Integer totalCount;
        private int fetched;
        private int saved;
        private int removed;
        private int calls;
    }
}
