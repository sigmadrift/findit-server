package com.findit.server.config;

import com.findit.server.application.collection.DaySyncService;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.stream.Stream;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * 수집 주기. 출처의 날짜는 한국 날짜이므로 서버 시간대(컨테이너는 UTC)와 무관하게 서울 기준으로 센다.
 *
 * <p>오늘과 어제는 하루 4번, 최근 7일 전체는 새벽 1번, 기동 직후 1번(최근 7일) 받는다.
 * 그보다 오래된 날 중 받은 적 없는 날은 새벽에 한 번, 정해진 일수만큼 채운다.</p>
 */
@Configuration
@EnableScheduling
public class SchedulingConfig {

    static final String ZONE = "Asia/Seoul";
    private static final int WEEK_DAYS = 7;

    private final DaySyncService daySyncService;
    private final TaskScheduler taskScheduler;
    private final int gapFillWindowDays;
    private final int gapFillMaxDaysPerRun;

    public SchedulingConfig(DaySyncService daySyncService, TaskScheduler taskScheduler,
                            @Value("${collection.gap-fill.window-days:180}") int gapFillWindowDays,
                            @Value("${collection.gap-fill.max-days-per-run:30}") int gapFillMaxDaysPerRun) {
        this.daySyncService = daySyncService;
        this.taskScheduler = taskScheduler;
        this.gapFillWindowDays = gapFillWindowDays;
        this.gapFillMaxDaysPerRun = gapFillMaxDaysPerRun;
    }

    /**
     * 기동 직후 최근 7일을 한 번 받는다. 7일치 첫 수집은 수 분 걸리므로 스케줄러 스레드에 넘겨
     * 기동(main 스레드)과 /actuator/health 를 막지 않는다.
     */
    @EventListener(ApplicationReadyEvent.class)
    public void collectOnStartup() {
        taskScheduler.schedule(this::collectLastWeek, Instant.now());
    }

    @Scheduled(cron = "0 10 0,6,12,18 * * *", zone = ZONE)
    public void collectRecentDays() {
        daySyncService.sync(recentDays(2));
    }

    @Scheduled(cron = "0 40 3 * * *", zone = ZONE)
    public void collectLastWeek() {
        daySyncService.sync(recentDays(WEEK_DAYS));
    }

    /** 최근 7일은 {@link #collectLastWeek()}가 받으므로 그 앞날까지만 본다. */
    @Scheduled(cron = "0 30 4 * * *", zone = ZONE)
    public void fillGaps() {
        LocalDate today = LocalDate.now(ZoneId.of(ZONE));
        daySyncService.fillGaps(today.minusDays(gapFillWindowDays), today.minusDays(WEEK_DAYS), gapFillMaxDaysPerRun);
    }

    /** 오늘부터 거슬러 {@code count}일. 최근 날짜를 먼저 받는다. */
    static List<LocalDate> recentDays(int count) {
        LocalDate today = LocalDate.now(ZoneId.of(ZONE));
        return Stream.iterate(today, day -> day.minusDays(1)).limit(count).toList();
    }
}
