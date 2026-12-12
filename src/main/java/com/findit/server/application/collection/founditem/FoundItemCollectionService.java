package com.findit.server.application.collection.founditem;

import com.findit.server.infrastructure.police.dto.PoliceApiFoundItem;
import com.findit.server.infrastructure.police.dto.PoliceApiFoundItemResponse;
import com.findit.server.domain.founditem.FoundItem;
import com.findit.server.infrastructure.police.mapper.DataValidator;
import com.findit.server.infrastructure.police.mapper.FoundItemMapper;
import com.findit.server.domain.founditem.FoundItemRepository;
import com.findit.server.infrastructure.police.client.PoliceApiClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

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
  private final ObjectMapper objectMapper;
  
  /**
   * 생성자
   *
   * @param apiClient    경찰청 API 클라이언트
   * @param repository   습득물 저장소
   * @param mapper       습득물 매퍼
   * @param validator    데이터 유효성 검증기
   * @param objectMapper JSON 객체 매퍼
   */
  public FoundItemCollectionService(PoliceApiClient apiClient,
    FoundItemRepository repository,
    FoundItemMapper mapper,
    DataValidator validator,
    ObjectMapper objectMapper) {
    this.apiClient = apiClient;
    this.repository = repository;
    this.mapper = mapper;
    this.validator = validator;
    this.objectMapper = objectMapper;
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
