package com.findit.server.application.collection.lostitem;

import com.findit.server.infrastructure.police.dto.PoliceApiLostItem;
import com.findit.server.infrastructure.police.dto.PoliceApiLostItemResponse;
import com.findit.server.domain.lostitem.LostItem;
import com.findit.server.infrastructure.police.mapper.DataValidator;
import com.findit.server.infrastructure.police.mapper.LostItemMapper;
import com.findit.server.domain.lostitem.LostItemRepository;
import com.findit.server.infrastructure.police.client.PoliceApiClient;
import io.micrometer.core.annotation.Timed;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.core.JsonProcessingException;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.ArrayList;

/**
 * 분실물 데이터 수집 서비스 경찰청 API에서 분실물 데이터를 수집하여 데이터베이스에 저장
 */
@Service
public class LostItemCollectionService {
  
  private static final Logger logger = LoggerFactory.getLogger(LostItemCollectionService.class);
  
  // 한 번 실행 시 최대 10페이지(페이지당 100건)만 저장
  private static final int MAX_PAGES = 10;
  
  private final PoliceApiClient apiClient;
  private final LostItemRepository repository;
  private final LostItemMapper mapper;
  private final DataValidator validator;
  private final Counter lostItemsFetchedCounter;
  private final Counter lostItemsSavedCounter;
  private final Counter lostItemsInvalidCounter;
  private final Timer fetchTimer;
  private final ObjectMapper objectMapper;
  
  /**
   * 생성자
   *
   * @param apiClient    경찰청 API 클라이언트
   * @param repository   분실물 저장소
   * @param mapper       분실물 매퍼
   * @param validator    데이터 유효성 검증기
   * @param registry     메트릭 레지스트리
   * @param objectMapper JSON 객체 매퍼
   */
  public LostItemCollectionService(PoliceApiClient apiClient,
    LostItemRepository repository,
    LostItemMapper mapper,
    DataValidator validator,
    MeterRegistry registry,
    ObjectMapper objectMapper) {
    this.apiClient = apiClient;
    this.repository = repository;
    this.mapper = mapper;
    this.validator = validator;
    
    // 메트릭 등록
    this.lostItemsFetchedCounter = registry.counter("api.lost_items.fetched");
    this.lostItemsSavedCounter = registry.counter("api.lost_items.saved");
    this.lostItemsInvalidCounter = registry.counter("api.lost_items.invalid");
    this.fetchTimer = registry.timer("api.lost_items.fetch_duration");
    // JSON 로깅용 ObjectMapper: null일 경우 기본 인스턴스 사용
    this.objectMapper = (objectMapper != null ? objectMapper
      : new com.fasterxml.jackson.databind.ObjectMapper());
  }
  
  /**
   * 경찰청 API에서 새로운 분실물 데이터를 가져와 저장
   *
   * @return 저장된 분실물 목록
   */
  @Timed(value = "lost_items.collection", description = "Time taken to collect lost items")
  public List<LostItem> fetchAndSaveNewItems() {
    if (!apiClient.isEnabled()) {
      logger.info("Police API 비활성화 상태로 분실물 신규 수집을 건너뜁니다.");
      return new ArrayList<>();
    }
    logger.info("Fetching new lost items from Police API");
    
    return fetchTimer.record(() -> {
      int totalSaved = 0;
      List<LostItem> savedItems = new ArrayList<>();
      
      try {
        // 날짜 범위 설정
        String endYmdStr = LocalDate.now().minusDays(1).format(DateTimeFormatter.BASIC_ISO_DATE);
        String startYmdStr = LocalDate.now().minusDays(7).format(DateTimeFormatter.BASIC_ISO_DATE);
        // API 호출 및 응답 처리
        PoliceApiLostItemResponse response = apiClient.fetchLostItems(1, 100, startYmdStr,
          endYmdStr);
        try {
          String json = objectMapper.writeValueAsString(response);
          logger.info("[분실물 DTO JSON]: {}", json);
        } catch (JsonProcessingException e) {
          logger.error("분실물 DTO JSON 변환 오류: {}", e.getMessage(), e);
        }
        List<PoliceApiLostItem> lostItems = response.getItems();
        logger.info("[분실물] API에서 받은 총 데이터 수: {}건", lostItems.size());
        if (!lostItems.isEmpty()) {
          lostItemsFetchedCounter.increment(lostItems.size());
          List<LostItem> mappedItems = mapper.mapList(lostItems);
          savedItems = saveItems(mappedItems);
          totalSaved = savedItems.size();
          lostItemsSavedCounter.increment(totalSaved);
          
          logger.info("[분실물] 신규 수집 저장 완료: {}건", totalSaved);
          return savedItems;
        } else {
          logger.warn("[분실물] API에서 빈 목록을 반환했습니다.");
        }
      } catch (org.springframework.web.client.HttpClientErrorException.TooManyRequests e) {
        logger.error("Too many requests error fetching lost items: {}", e.getMessage(), e);
      } catch (Exception e) {
        logger.error("Error fetching or saving lost items: {}", e.getMessage(), e);
      }
      return savedItems;
    });
  }
  
  /**
   * 분실물 데이터를 처리하고 저장
   *
   * @param items 처리할 분실물 목록
   * @return 저장된 분실물 목록
   */
  private List<LostItem> saveItems(List<LostItem> items) {
    List<LostItem> savedItems = new ArrayList<>();
    
    for (LostItem item : items) {
      if (!validator.isValidLostItem(item)) {
        logger.warn("Skipping invalid lost item: {}", item.getAtcId());
        lostItemsInvalidCounter.increment();
        continue;
      }
      
      // 중복 검사
      if (!repository.existsByAtcId(item.getAtcId())) {
        LostItem savedItem = repository.save(item);
        savedItems.add(savedItem);
      }
    }
    
    return savedItems;
  }
  
  /**
   * (스케줄러용) 지난 7일 범위의 분실물을 upsert 하고 신규 아이템만 반환
   */
  public List<LostItem> collectAndSaveUniqueItems() {
    return collectAndSaveUniqueItems(7);
  }

  /**
   * (스케줄러용) (오늘-lookbackDays)~오늘 범위의 분실물을 upsert 하고 신규 아이템만 반환
   *
   * @param lookbackDays 조회 시작일 = 오늘 - lookbackDays
   * @return DB에 처음 저장된 분실물 목록 (기존 아이템 갱신분 제외)
   */
  public List<LostItem> collectAndSaveUniqueItems(int lookbackDays) {
    if (!apiClient.isEnabled()) {
      logger.info("Police API 비활성화 상태로 분실물 배치 수집을 건너뜁니다.");
      return new ArrayList<>();
    }
    List<LostItem> newItems = new ArrayList<>();
    int upserted = 0;
    LocalDate now = LocalDate.now();
    String endYmd = now.format(DateTimeFormatter.BASIC_ISO_DATE);
    String startYmd = now.minusDays(lookbackDays).format(DateTimeFormatter.BASIC_ISO_DATE);
    int page = 1;
    while (page <= MAX_PAGES) {
      PoliceApiLostItemResponse response = apiClient.fetchLostItems(page, 100, startYmd, endYmd);
      try {
        String json = objectMapper.writeValueAsString(response);
        logger.debug("[분실물 DTO JSON, page {}]: {}", page, json);
      } catch (JsonProcessingException e) {
        logger.error("분실물 DTO JSON 변환 오류: {}", e.getMessage(), e);
      }
      List<PoliceApiLostItem> lostItems = response.getItems();
      logger.debug("[분실물] 페이지{} API 반환 데이터 수: {}건", page, lostItems.size());
      if (lostItems.isEmpty()) {
        break;
      }
      List<LostItem> mappedItems = mapper.mapList(lostItems);
      // 유효성 검증
      List<LostItem> validItems = mappedItems.stream()
        .filter(validator::isValidLostItem)
        .toList();
      if (!validItems.isEmpty()) {
        Set<String> existingIds = new HashSet<>(repository.findExistingAtcIds(
          validItems.stream().map(LostItem::getAtcId).toList()));
        repository.upsertBatch(validItems);
        upserted += validItems.size();
        validItems.stream()
          .filter(item -> !existingIds.contains(item.getAtcId()))
          .forEach(newItems::add);
      }
      page++;
    }

    logger.info("[분실물] 배치 저장 완료: upsert {}건, 신규 {}건 (조회기간 {}~{})",
      upserted, newItems.size(), startYmd, endYmd);
    return newItems;
  }

  public boolean isCollectionEnabled() {
    return apiClient.isEnabled();
  }
}
