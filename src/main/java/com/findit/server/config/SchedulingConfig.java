package com.findit.server.config;

import com.findit.server.domain.founditem.FoundItem;
import com.findit.server.domain.lostitem.LostItem;
import com.findit.server.application.collection.founditem.FoundItemCollectionService;
import com.findit.server.application.collection.lostitem.LostItemCollectionService;
import com.findit.server.application.notification.NotificationApplicationService;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.event.EventListener;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * 스케줄링 구성 클래스 정기적인 데이터 수집 작업을 스케줄링
 *
 * <p>증분 동기화(매시)와 백필(매일)의 2단 구성:
 * <ul>
 *   <li>증분: 짧은 조회 범위(기본 어제~오늘)로 자주 돌면서 신규 습득물 키워드 알림을 빠르게 생성</li>
 *   <li>백필: 긴 조회 범위(기본 지난 7일)로 하루 1회, 늦게 등록된 건을 회수</li>
 * </ul>
 * 수집 서비스가 신규 아이템만 반환하므로 두 작업이 겹쳐도 알림은 중복 생성되지 않는다.
 */
@Configuration
@EnableScheduling
public class SchedulingConfig {

  private final LostItemCollectionService lostItemService;
  private final FoundItemCollectionService foundItemService;
  private final NotificationApplicationService notificationService;
  private final Logger logger = LoggerFactory.getLogger(SchedulingConfig.class);

  @Value("${police.api.sync.incremental-lookback-days:1}")
  private int incrementalLookbackDays;

  @Value("${police.api.sync.backfill-lookback-days:7}")
  private int backfillLookbackDays;

  public SchedulingConfig(LostItemCollectionService lostItemService,
    FoundItemCollectionService foundItemService,
    NotificationApplicationService notificationService) {
    this.lostItemService = lostItemService;
    this.foundItemService = foundItemService;
    this.notificationService = notificationService;
  }

  /**
   * 증분 동기화: 매시 5분(기본), 조회 범위 (오늘-1일)~오늘. 앱 기동 직후에도 1회 실행
   */
  @EventListener(ApplicationReadyEvent.class)
  @Scheduled(cron = "${police.api.sync.incremental-cron:0 5 * * * *}")
  public void collectRecentItems() {
    collectAndNotify(incrementalLookbackDays, "증분");
  }

  /**
   * 백필: 매일 03:30(기본), 조회 범위 (오늘-7일)~오늘. 경찰청에 늦게 등록된 건 회수
   */
  @Scheduled(cron = "${police.api.sync.backfill-cron:0 30 3 * * *}")
  public void backfillItems() {
    collectAndNotify(backfillLookbackDays, "백필");
  }

  private void collectAndNotify(int lookbackDays, String label) {
    if (!lostItemService.isCollectionEnabled() || !foundItemService.isCollectionEnabled()) {
      logger.info("Police API 비활성화 상태로 스케줄 데이터 수집을 건너뜁니다.");
      return;
    }
    logger.info("[스케줄:{}] 분실물/습득물 데이터 수집 시작 (조회 {}일)", label, lookbackDays);
    try {
      List<LostItem> lostNew = lostItemService.collectAndSaveUniqueItems(lookbackDays);
      List<FoundItem> foundNew = foundItemService.collectAndSaveUniqueItems(lookbackDays);
      logger.info("[스케줄:{}] 신규 저장: 분실물 {}건, 습득물 {}건", label, lostNew.size(), foundNew.size());
      // 신규 습득물 → 사용자 키워드 매칭 알림 생성
      int notified = notificationService.generateForNewFoundItems(foundNew);
      logger.info("[스케줄:{}] 키워드 알림 {}건 생성", label, notified);
    } catch (Exception e) {
      logger.error("[스케줄:{}] 분실물/습득물 데이터 수집 중 오류: {}", label, e.getMessage(), e);
    }
  }
}
