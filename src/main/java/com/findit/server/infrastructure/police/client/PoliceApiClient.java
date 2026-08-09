package com.findit.server.infrastructure.police.client;

import com.findit.server.infrastructure.police.dto.PoliceApiFoundItemResponse;
import com.findit.server.infrastructure.police.dto.PoliceApiLostItemResponse;
import com.findit.server.infrastructure.police.dto.PoliceApiLostItem;
import com.findit.server.infrastructure.police.dto.PoliceApiFoundItem;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import java.util.Collections;
import java.net.URI;
import java.net.URISyntaxException;
import jakarta.xml.bind.JAXBContext;
import jakarta.xml.bind.JAXBException;
import jakarta.xml.bind.Unmarshaller;
import java.io.StringReader;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.core.JsonProcessingException;
import java.util.ArrayList;
import java.util.List;

/**
 * 경찰청 API 클라이언트 서비스 외부 경찰청 API와 통신하여 분실물 및 습득물 데이터를 가져옴
 */
@Service
public class PoliceApiClient {
  
  private static final Logger logger = LoggerFactory.getLogger(PoliceApiClient.class);
  // 로그에 남길 응답 본문 최대 길이
  private static final int MAX_BODY_LOG_LENGTH = 500;
  // API Operation Paths
  private final String lostItemListPath;
  private final String foundItemListPath;
  private final RestTemplate restTemplate;
  private final String policeApiBaseUrl;
  private final String serviceKey;
  private final boolean enabled;
  
  /**
   * 생성자
   *
   * @param restTemplate      RestTemplate 인스턴스
   * @param policeApiBaseUrl  경찰청 API 기본 URL (e.g., http://apis.data.go.kr/1320000)
   * @param serviceKey        API 서비스 키
   * @param lostItemListPath  분실물 목록 API 경로
   * @param foundItemListPath 습득물 목록 API 경로
   */
  public PoliceApiClient(RestTemplate restTemplate,
    @Value("${police.api.base-url}") String policeApiBaseUrl,
    @Value("${police.api.service-key:}") String serviceKey,
    @Value("${police.api.lost-items-url}") String lostItemListPath,
    @Value("${police.api.found-items-url}") String foundItemListPath,
    @Value("${police.api.enabled:false}") boolean apiEnabled) {
    this.restTemplate = restTemplate;
    this.policeApiBaseUrl = policeApiBaseUrl;
    this.serviceKey = serviceKey;
    this.lostItemListPath = lostItemListPath;
    this.foundItemListPath = foundItemListPath;
    this.enabled = apiEnabled && serviceKey != null && !serviceKey.isBlank();

    if (!this.enabled) {
      logger.warn("Police API 호출이 비활성화되었습니다. 저장된 데이터만 사용합니다.");
    }
  }

  /**
   * 외부 경찰청 API 호출 가능 여부 반환
   */
  public boolean isEnabled() {
    return enabled;
  }

  /**
   * 경찰청 API에서 분실물 데이터 목록을 가져옴 오류 발생 시 재시도 로직 포함
   *
   * @param pageNo    페이지 번호
   * @param numOfRows 한 페이지 결과 수
   * @param startYmd  검색 시작일 (YYYYMMDD, 옵션)
   * @param endYmd    검색 종료일 (YYYYMMDD, 옵션)
   * @return PoliceApiLostItemResponse 분실물 API 응답 객체
   */
  @Retryable(value = {RestClientException.class}, maxAttempts = 3, backoff = @Backoff(delay = 1000))
  public PoliceApiLostItemResponse fetchLostItems(int pageNo, int numOfRows, String startYmd,
    String endYmd) {
    if (!enabled) {
      logger.debug("Police API 비활성화 상태로 분실물 데이터를 호출하지 않습니다.");
      return buildDisabledLostResponse();
    }
    logger.info("Fetching lost items from Police API with URL: {}",
      policeApiBaseUrl + lostItemListPath);
    
    // serviceKey는 인코딩하지 않고, properties에 저장된 값을 그대로 사용
    StringBuilder urlBuilder = new StringBuilder();
    urlBuilder.append(policeApiBaseUrl).append(lostItemListPath)
      .append("?serviceKey=").append(serviceKey)
      .append("&pageNo=").append(pageNo)
      .append("&numOfRows=").append(numOfRows);
    if (startYmd != null && !startYmd.trim().isEmpty() && !"null".equalsIgnoreCase(
      startYmd.trim())) {
      urlBuilder.append("&START_YMD=").append(startYmd);
    }
    if (endYmd != null && !endYmd.trim().isEmpty() && !"null".equalsIgnoreCase(endYmd.trim())) {
      urlBuilder.append("&END_YMD=").append(endYmd);
    }
    String url = urlBuilder.toString();
    URI uri;
    try {
      uri = new URI(url);
    } catch (URISyntaxException e) {
      logger.error("Error creating URI for lost items: {}", e.getMessage(), e);
      PoliceApiLostItemResponse errorResponse = new PoliceApiLostItemResponse();
      errorResponse.setItems(Collections.emptyList());
      return errorResponse;
    }
    try {
      // Raw XML 응답 수신 및 로깅
      ResponseEntity<String> xmlResponse = restTemplate.getForEntity(uri, String.class);
      String xmlBody = xmlResponse.getBody();
      if (xmlBody == null) xmlBody = "";
      // BOM 제거 후 trim
      xmlBody = xmlBody.replace("\uFEFF", "").trim();
      logger.debug("[Raw XML 분실물 응답]\n{}", truncateForLog(xmlBody));
      // JSON 응답 처리 (XML 대신 JSON이 반환된 경우)
      if (xmlBody.startsWith("{")) {
        try {
          ObjectMapper objectMapper = new ObjectMapper();
          JsonNode root = objectMapper.readTree(xmlBody);
          JsonNode respNode = root.has("response") ? root.get("response") : root;
          JsonNode headerNode = respNode.path("header");
          PoliceApiLostItemResponse jsonResponse = new PoliceApiLostItemResponse();
          PoliceApiLostItemResponse.Header header = new PoliceApiLostItemResponse.Header();
          header.setResultCode(headerNode.path("resultCode").asText());
          header.setResultMsg(headerNode.path("resultMsg").asText());
          jsonResponse.setHeader(header);
          // 아이템 리스트 추출
          List<PoliceApiLostItem> itemList = new ArrayList<>();
          JsonNode itemsContainer = respNode.path("body").path("items");
          JsonNode itemsNode = itemsContainer.has("item") ? itemsContainer.path("item") : itemsContainer;
          if (itemsNode.isArray()) {
            for (JsonNode itemNode : itemsNode) {
              try {
                itemList.add(objectMapper.treeToValue(itemNode, PoliceApiLostItem.class));
              } catch (JsonProcessingException ex) {
                logger.error("JSON 아이템 변환 오류: {}", ex.getMessage(), ex);
              }
            }
          } else if (itemsNode.isObject()) {
            try {
              itemList.add(objectMapper.treeToValue(itemsNode, PoliceApiLostItem.class));
            } catch (JsonProcessingException ex) {
              logger.error("JSON 아이템 변환 오류: {}", ex.getMessage(), ex);
            }
          }
          jsonResponse.setItems(itemList);
          return jsonResponse;
        } catch (Exception e) {
          logger.error("JSON 파싱 오류(분실물): {}. Response JSON:\n{}", e.getMessage(),
            truncateForLog(xmlBody), e);
          PoliceApiLostItemResponse errorResponseJson = new PoliceApiLostItemResponse();
          errorResponseJson.setItems(Collections.emptyList());
          return errorResponseJson;
        }
      }
      // 수동 JAXB 언마샬링
      PoliceApiLostItemResponse lostItemResponse;
      try {
        JAXBContext jc = JAXBContext.newInstance(PoliceApiLostItemResponse.class);
        Unmarshaller um = jc.createUnmarshaller();
        lostItemResponse = (PoliceApiLostItemResponse) um.unmarshal(new StringReader(xmlBody));
      } catch (JAXBException e) {
        logger.error("XML 언마샬링 오류(분실물): {}. Response XML:\n{}", e.getMessage(),
          truncateForLog(xmlBody), e);
        lostItemResponse = new PoliceApiLostItemResponse();
        lostItemResponse.setItems(Collections.emptyList());
      }
      logger.info("Parsed lost items. Total: {}, Page: {}, Rows: {}",
        lostItemResponse.getTotalCount(), lostItemResponse.getPageNo(), lostItemResponse.getNumOfRows());
      return lostItemResponse;
    } catch (RestClientException e) {
      logger.error("Error fetching lost items from Police API (URL: {}): {}",
        policeApiBaseUrl + lostItemListPath, e.getMessage(), e);
      throw e;
    } catch (Exception e) {
      logger.error("Unexpected error fetching lost items from Police API (URL: {}): {}",
        policeApiBaseUrl + lostItemListPath, e.getMessage(), e);
      PoliceApiLostItemResponse errorResponse = new PoliceApiLostItemResponse();
      errorResponse.setItems(Collections.emptyList());
      return errorResponse;
    }
  }
  
  /**
   * 경찰청 API에서 습득물 데이터 목록을 가져옴 오류 발생 시 재시도 로직 포함
   *
   * @param pageNo    페이지 번호
   * @param numOfRows 한 페이지 결과 수
   * @param startYmd  검색 시작일 (YYYYMMDD, 옵션)
   * @param endYmd    검색 종료일 (YYYYMMDD, 옵션)
   * @return PoliceApiFoundItemResponse 습득물 API 응답 객체
   */
  @Retryable(value = {RestClientException.class}, maxAttempts = 3, backoff = @Backoff(delay = 1000))
  public PoliceApiFoundItemResponse fetchFoundItems(int pageNo, int numOfRows, String startYmd,
    String endYmd) {
    if (!enabled) {
      logger.debug("Police API 비활성화 상태로 습득물 데이터를 호출하지 않습니다.");
      return buildDisabledFoundResponse();
    }
    logger.info("Fetching found items from Police API with URL: {}", policeApiBaseUrl + foundItemListPath);
    
    // serviceKey는 인코딩하지 않고, properties에 저장된 값을 그대로 사용
    StringBuilder urlBuilder = new StringBuilder();
    urlBuilder.append(policeApiBaseUrl).append(foundItemListPath)
      .append("?serviceKey=").append(serviceKey)
      .append("&pageNo=").append(pageNo)
      .append("&numOfRows=").append(numOfRows);
    if (startYmd != null && !startYmd.trim().isEmpty() && !"null".equalsIgnoreCase(
      startYmd.trim())) {
      urlBuilder.append("&START_YMD=").append(startYmd);
    }
    if (endYmd != null && !endYmd.trim().isEmpty() && !"null".equalsIgnoreCase(endYmd.trim())) {
      urlBuilder.append("&END_YMD=").append(endYmd);
    }
    String url = urlBuilder.toString();
    URI uri;
    try {
      uri = new URI(url);
    } catch (URISyntaxException e) {
      logger.error("Error creating URI for found items: {}", e.getMessage(), e);
      PoliceApiFoundItemResponse errorResponse = new PoliceApiFoundItemResponse();
      errorResponse.setItems(Collections.emptyList());
      return errorResponse;
    }
    try {
      // Raw XML 응답 수신 및 로깅
      ResponseEntity<String> xmlResponse = restTemplate.getForEntity(uri, String.class);
      String xmlBody = xmlResponse.getBody();
      if (xmlBody == null) xmlBody = "";
      // BOM 제거 후 trim
      xmlBody = xmlBody.replace("\uFEFF", "").trim();
      logger.debug("[Raw XML 습득물 응답]\n{}", truncateForLog(xmlBody));
      // JSON 응답 처리 (XML 대신 JSON이 반환된 경우)
      if (xmlBody.startsWith("{")) {
        try {
          ObjectMapper objectMapper = new ObjectMapper();
          JsonNode root = objectMapper.readTree(xmlBody);
          JsonNode respNode = root.has("response") ? root.get("response") : root;
          JsonNode headerNode = respNode.path("header");
          PoliceApiFoundItemResponse jsonResponse = new PoliceApiFoundItemResponse();
          PoliceApiFoundItemResponse.Header header = new PoliceApiFoundItemResponse.Header();
          header.setResultCode(headerNode.path("resultCode").asText());
          header.setResultMsg(headerNode.path("resultMsg").asText());
          jsonResponse.setHeader(header);
          // 아이템 리스트 추출
          List<PoliceApiFoundItem> itemList = new ArrayList<>();
          JsonNode itemsContainer = respNode.path("body").path("items");
          JsonNode itemsNode = itemsContainer.has("item") ? itemsContainer.path("item") : itemsContainer;
          if (itemsNode.isArray()) {
            for (JsonNode itemNode : itemsNode) {
              try {
                itemList.add(objectMapper.treeToValue(itemNode, PoliceApiFoundItem.class));
              } catch (JsonProcessingException ex) {
                logger.error("JSON 아이템 변환 오류: {}", ex.getMessage(), ex);
              }
            }
          } else if (itemsNode.isObject()) {
            try {
              itemList.add(objectMapper.treeToValue(itemsNode, PoliceApiFoundItem.class));
            } catch (JsonProcessingException ex) {
              logger.error("JSON 아이템 변환 오류: {}", ex.getMessage(), ex);
            }
          }
          jsonResponse.setItems(itemList);
          return jsonResponse;
        } catch (Exception e) {
          logger.error("JSON 파싱 오류(습득물): {}. Response JSON:\n{}", e.getMessage(),
            truncateForLog(xmlBody), e);
          PoliceApiFoundItemResponse errorResponseJson = new PoliceApiFoundItemResponse();
          errorResponseJson.setItems(Collections.emptyList());
          return errorResponseJson;
        }
      }
      // 수동 JAXB 언마샬링
      PoliceApiFoundItemResponse foundItemResponse;
      try {
        JAXBContext jc = JAXBContext.newInstance(PoliceApiFoundItemResponse.class);
        Unmarshaller um = jc.createUnmarshaller();
        foundItemResponse = (PoliceApiFoundItemResponse) um.unmarshal(new StringReader(xmlBody));
      } catch (JAXBException e) {
        logger.error("XML 언마샬링 오류(습득물): {}. Response XML:\n{}", e.getMessage(),
          truncateForLog(xmlBody), e);
        foundItemResponse = new PoliceApiFoundItemResponse();
        foundItemResponse.setItems(Collections.emptyList());
      }
      logger.info("Parsed found items. Total: {}, Page: {}, Rows: {}",
        foundItemResponse.getTotalCount(), foundItemResponse.getPageNo(), foundItemResponse.getNumOfRows());
      return foundItemResponse;
    } catch (RestClientException e) {
      logger.error("Error fetching found items from Police API (URL: {}): {}",
        policeApiBaseUrl + foundItemListPath, e.getMessage(), e);
      throw e;
    } catch (Exception e) {
      logger.error("Unexpected error fetching found items from Police API (URL: {}): {}",
        policeApiBaseUrl + foundItemListPath, e.getMessage(), e);
      PoliceApiFoundItemResponse errorResponse = new PoliceApiFoundItemResponse();
      errorResponse.setItems(Collections.emptyList());
      return errorResponse;
    }
  }

  /**
   * 로그 출력용 응답 본문 길이 제한 (앞 {@value #MAX_BODY_LOG_LENGTH}자만 남김)
   */
  private static String truncateForLog(String body) {
    if (body == null || body.length() <= MAX_BODY_LOG_LENGTH) {
      return body;
    }
    return body.substring(0, MAX_BODY_LOG_LENGTH) + "... (truncated, total " + body.length() + " chars)";
  }

  private PoliceApiLostItemResponse buildDisabledLostResponse() {
    PoliceApiLostItemResponse response = new PoliceApiLostItemResponse();
    PoliceApiLostItemResponse.Header header = new PoliceApiLostItemResponse.Header();
    header.setResultCode("API_DISABLED");
    header.setResultMsg("Police API disabled");
    response.setHeader(header);
    response.setItems(Collections.emptyList());
    return response;
  }

  private PoliceApiFoundItemResponse buildDisabledFoundResponse() {
    PoliceApiFoundItemResponse response = new PoliceApiFoundItemResponse();
    PoliceApiFoundItemResponse.Header header = new PoliceApiFoundItemResponse.Header();
    header.setResultCode("API_DISABLED");
    header.setResultMsg("Police API disabled");
    response.setHeader(header);
    response.setItems(Collections.emptyList());
    return response;
  }
}
