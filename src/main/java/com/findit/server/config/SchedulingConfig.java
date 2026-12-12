package com.findit.server.config;

import com.findit.server.application.collection.DaySyncService;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.stream.Stream;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * 수집 주기. 출처의 날짜는 한국 날짜이므로 서버 시간대(컨테이너는 UTC)와 무관하게 서울 기준으로 센다.
 *
 * <p>오늘과 어제는 하루 4번, 최근 7일 전체는 새벽 1번, 기동 직후 1번(최근 7일) 받는다.</p>
 */
@Configuration
@EnableScheduling
public class SchedulingConfig {

    static final String ZONE = "Asia/Seoul";

    private final DaySyncService daySyncService;
    private final TaskScheduler taskScheduler;

    public SchedulingConfig(DaySyncService daySyncService, TaskScheduler taskScheduler) {
        this.daySyncService = daySyncService;
        this.taskScheduler = taskScheduler;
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
        daySyncService.sync(recentDays(7));
    }

    /** 오늘부터 거슬러 {@code count}일. 최근 날짜를 먼저 받는다. */
    static List<LocalDate> recentDays(int count) {
        LocalDate today = LocalDate.now(ZoneId.of(ZONE));
        return Stream.iterate(today, day -> day.minusDays(1)).limit(count).toList();
    }
}
