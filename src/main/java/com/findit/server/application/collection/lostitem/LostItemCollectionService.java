package com.findit.server.application.collection.lostitem;

import com.findit.server.infrastructure.police.dto.PoliceApiLostItem;
import com.findit.server.infrastructure.police.dto.PoliceApiLostItemResponse;
import com.findit.server.domain.lostitem.LostItem;
import com.findit.server.infrastructure.police.mapper.DataValidator;
import com.findit.server.infrastructure.police.mapper.LostItemMapper;
import com.findit.server.domain.lostitem.LostItemRepository;
import com.findit.server.infrastructure.police.client.PoliceApiClient;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.core.JsonProcessingException;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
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
    // JSON 로깅용 ObjectMapper: null일 경우 기본 인스턴스 사용
    this.objectMapper = (objectMapper != null ? objectMapper
      : new com.fasterxml.jackson.databind.ObjectMapper());
  }
  
  /**
   * (스케줄러용) 중복 발견 전까지 분실물 데이터를 저장
   *
   * @return 저장된 분실물 목록
   */
  public List<LostItem> collectAndSaveUniqueItems() {
    if (!apiClient.isEnabled()) {
      logger.info("Police API 비활성화 상태로 분실물 배치 수집을 건너뜁니다.");
      return new ArrayList<>();
    }
    List<LostItem> savedItems = new ArrayList<>();
    LocalDate now = LocalDate.now();
    String endYmd = now.format(DateTimeFormatter.BASIC_ISO_DATE);
    String startYmd = now.minusDays(7).format(DateTimeFormatter.BASIC_ISO_DATE);
    int page = 1;
    while (page <= MAX_PAGES) {
      PoliceApiLostItemResponse response = apiClient.fetchLostItems(page, 100, startYmd, endYmd);
      try {
        String json = objectMapper.writeValueAsString(response);
        logger.info("[분실물 DTO JSON, page {}]: {}", page, json);
      } catch (JsonProcessingException e) {
        logger.error("분실물 DTO JSON 변환 오류: {}", e.getMessage(), e);
      }
      List<PoliceApiLostItem> lostItems = response.getItems();
      logger.info("[분실물] 페이지{} API 반환 데이터 수: {}건", page, lostItems.size());
      if (lostItems.isEmpty()) {
        break;
      }
      List<LostItem> mappedItems = mapper.mapList(lostItems);
      // 유효성 검증
      List<LostItem> validItems = mappedItems.stream()
        .filter(validator::isValidLostItem)
        .toList();
      
      repository.upsertBatch(validItems);
      savedItems.addAll(validItems);
      page++;
    }
    
    logger.info("[분실물] 전체 배치 저장 완료: {}건", savedItems.size());
    return savedItems;
  }

  public boolean isCollectionEnabled() {
    return apiClient.isEnabled();
  }
}
