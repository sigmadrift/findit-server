package com.findit.server.application.collection.founditem;

import com.findit.server.infrastructure.police.dto.PoliceApiFoundItem;
import com.findit.server.infrastructure.police.dto.PoliceApiFoundItemResponse;
import com.findit.server.domain.founditem.FoundItem;
import com.findit.server.infrastructure.police.mapper.DataValidator;
import com.findit.server.infrastructure.police.mapper.FoundItemMapper;
import com.findit.server.domain.founditem.FoundItemRepository;
import com.findit.server.infrastructure.police.client.PoliceApiClient;
import io.micrometer.core.annotation.Timed;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.core.JsonProcessingException;

/**
 * 습득물 데이터 수집 서비스 경찰청 API에서 습득물 데이터를 수집하여 데이터베이스에 저장
 */
@Service
public class FoundItemCollectionService {
  
  private static final Logger logger = LoggerFactory.getLogger(FoundItemCollectionService.class);
  
  // 한 번 실행 시 최대 10페이지(페이지당 100건)만 저장
  private static final int MAX_PAGES = 10;
  
  private final PoliceApiClient apiClient;
  private final FoundItemRepository repository;
  private final FoundItemMapper mapper;
  private final DataValidator validator;
  private final Counter foundItemsFetchedCounter;
  private final Counter foundItemsSavedCounter;
  private final Counter foundItemsInvalidCounter;
  private final Timer fetchTimer;
  private final ObjectMapper objectMapper;
  
  /**
   * 생성자
   *
   * @param apiClient    경찰청 API 클라이언트
   * @param repository   습득물 저장소
   * @param mapper       습득물 매퍼
   * @param validator    데이터 유효성 검증기
   * @param registry     메트릭 레지스트리
   * @param objectMapper JSON 객체 매퍼
   */
  public FoundItemCollectionService(PoliceApiClient apiClient,
    FoundItemRepository repository,
    FoundItemMapper mapper,
    DataValidator validator,
    MeterRegistry registry,
    ObjectMapper objectMapper) {
    this.apiClient = apiClient;
    this.repository = repository;
    this.mapper = mapper;
    this.validator = validator;
    this.objectMapper = objectMapper;
    
    // 메트릭 등록
    this.foundItemsFetchedCounter = registry.counter("api.found_items.fetched");
    this.foundItemsSavedCounter = registry.counter("api.found_items.saved");
    this.foundItemsInvalidCounter = registry.counter("api.found_items.invalid");
    this.fetchTimer = registry.timer("api.found_items.fetch_duration");
  }
  
  /**
   * 경찰청 API에서 새로운 습득물 데이터를 가져와 저장
   *
   * @return 저장된 습득물 목록
   */
  @Transactional
  @Timed(value = "found_items.collection", description = "Time taken to collect found items")
  public List<FoundItem> fetchAndSaveNewItems() {
    if (!apiClient.isEnabled()) {
      logger.info("Police API 비활성화 상태로 습득물 신규 수집을 건너뜁니다.");
      return new ArrayList<>();
    }
    logger.info("Fetching new found items from Police API");
    
    return fetchTimer.record(() -> {
      int totalSaved = 0;
      List<FoundItem> savedItems = new ArrayList<>();
      
      try {
        // 날짜 범위 설정
        String endYmdStr = LocalDate.now().minusDays(1).format(DateTimeFormatter.BASIC_ISO_DATE);
        String startYmdStr = LocalDate.now().minusDays(7).format(DateTimeFormatter.BASIC_ISO_DATE);
        
        // API 호출 및 응답 처리
        PoliceApiFoundItemResponse response = apiClient.fetchFoundItems(1, 100, startYmdStr,
          endYmdStr);
        try {
          String json = objectMapper.writeValueAsString(response);
          logger.info("[습득물 DTO JSON]: {}", json);
        } catch (JsonProcessingException e) {
          logger.error("습득물 DTO JSON 변환 오류: {}", e.getMessage(), e);
        }
        
        List<PoliceApiFoundItem> foundItems = response.getItems();
        logger.info("[습득물] API에서 받은 총 데이터 수: {}건", foundItems.size());
        
        if (!foundItems.isEmpty()) {
          foundItemsFetchedCounter.increment(foundItems.size());
          List<FoundItem> mappedItems = mapper.mapList(foundItems);
          savedItems = saveItems(mappedItems);
          totalSaved = savedItems.size();
          foundItemsSavedCounter.increment(totalSaved);
          
          logger.info("[습득물] 신규 수집 저장 완료: {}건", totalSaved);
          return savedItems;
        } else {
          logger.warn("[습득물] API에서 빈 목록을 반환했습니다.");
        }
      } catch (org.springframework.web.client.HttpClientErrorException.TooManyRequests e) {
        logger.error("Too many requests error fetching found items: {}", e.getMessage(), e);
      } catch (Exception e) {
        logger.error("Error fetching or saving found items: {}", e.getMessage(), e);
      }
      return savedItems;
    });
  }
  
  /**
   * 습득물 데이터를 처리하고 저장
   *
   * @param items 처리할 습득물 목록
   * @return 저장된 습득물 목록
   */
  private List<FoundItem> saveItems(List<FoundItem> items) {
    List<FoundItem> savedItems = new ArrayList<>();
    
    for (FoundItem item : items) {
      if (!validator.isValidFoundItem(item)) {
        logger.warn("Skipping invalid found item: {}", item.getAtcId());
        foundItemsInvalidCounter.increment();
        continue;
      }
      
      // 중복 검사
      if (!repository.existsByAtcId(item.getAtcId())) {
        FoundItem savedItem = repository.save(item);
        savedItems.add(savedItem);
      }
    }
    
    return savedItems;
  }
  
  /**
   * (스케줄러용) 최근 7일 습득물을 upsert 로 동기화하고, 이번 실행에서 '처음' 저장된(신규) 항목만 반환한다.
   * 반환된 신규 목록이 키워드 알림 생성의 입력이 되므로, 기존 항목을 신규로 잘못 분류하면 중복 알림이 발생한다.
   *
   * @return 이번 실행에서 신규로 저장된 습득물 목록
   */
  public List<FoundItem> collectAndSaveUniqueItems() {
    if (!apiClient.isEnabled()) {
      logger.info("Police API 비활성화 상태로 습득물 배치 수집을 건너뜁니다.");
      return new ArrayList<>();
    }
    List<FoundItem> newItems = new ArrayList<>();
    LocalDate now = LocalDate.now();
    String endYmd = now.format(DateTimeFormatter.BASIC_ISO_DATE);
    String startYmd = now.minusDays(7).format(DateTimeFormatter.BASIC_ISO_DATE);
    int page = 1;
    while (page <= MAX_PAGES) {
      PoliceApiFoundItemResponse response = apiClient.fetchFoundItems(page, 100, startYmd, endYmd);
      try {
        String json = objectMapper.writeValueAsString(response);
        logger.info("[습득물 DTO JSON, page {}]: {}", page, json);
      } catch (JsonProcessingException e) {
        logger.error("습득물 DTO JSON 변환 오류: {}", e.getMessage(), e);
      }
      List<PoliceApiFoundItem> foundItems = response.getItems();
      logger.info("[습득물] 페이지{} API 반환 데이터 수: {}건", page, foundItems.size());
      if (foundItems.isEmpty()) {
        break;
      }
      
      List<FoundItem> mappedItems = mapper.mapList(foundItems);
      List<FoundItem> validItems = mappedItems.stream()
        .filter(validator::isValidFoundItem)
        .toList();
      // 유효 데이터가 없으면(빈 페이지 등) 종료
      if (validItems.isEmpty()) {
        break;
      }
      // upsert 전에 이미 저장된 atc_id 를 조회해, 이번에 '처음' 들어온 항목만 신규로 분류한다.
      // (upsert 는 기존 항목도 갱신하므로 저장 건수만으로는 신규 여부를 알 수 없다.)
      Set<String> existingIds = new HashSet<>(repository.findExistingAtcIds(
        validItems.stream().map(FoundItem::getAtcId).toList()));
      validItems.stream()
        .filter(item -> !existingIds.contains(item.getAtcId()))
        .forEach(newItems::add);
      repository.upsertBatch(validItems); // 기존 항목은 최신 정보로 갱신
      page++;
    }

    logger.info("[습득물] 배치 동기화 완료: 신규 {}건 (최근 7일 갱신 포함)", newItems.size());

    return newItems;
  }

  public boolean isCollectionEnabled() {
    return apiClient.isEnabled();
  }
}
