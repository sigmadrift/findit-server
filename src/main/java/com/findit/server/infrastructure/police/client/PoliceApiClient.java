package com.findit.server.infrastructure.police.client;

import com.findit.server.application.collection.ItemSourceRejectedException;
import com.findit.server.infrastructure.police.dto.PoliceApiErrorResponse;
import com.findit.server.infrastructure.police.dto.PoliceApiResponse;
import jakarta.xml.bind.JAXBContext;
import jakarta.xml.bind.JAXBException;
import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.RequestEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

/**
 * 경찰청 목록 API(apis.data.go.kr/1320000) 클라이언트. 오퍼레이션 경로와 응답 타입만 다르고 호출 방식은 같다.
 *
 * <p>실패는 예외로 알린다. 게이트웨이가 요청을 거부하면 {@link ItemSourceRejectedException},
 * 전송·파싱 실패는 {@link PoliceApiException}이다. 예외 메시지와 로그에는 서비스 키가 들어가지 않는다.</p>
 */
@Service
public class PoliceApiClient {

    private static final Logger logger = LoggerFactory.getLogger(PoliceApiClient.class);
    private static final String MASK = "***";

    private final RestTemplate restTemplate;
    private final String baseUrl;
    /** URL 에 그대로 붙일 수 있게 인코딩된 키. 포털이 주는 "Encoding" 키와 "Decoding" 키를 모두 받는다. */
    private final String encodedKey;
    private final String decodedKey;
    private final boolean enabled;
    private final Map<Class<?>, JAXBContext> jaxbContexts = new ConcurrentHashMap<>();

    public PoliceApiClient(RestTemplate restTemplate,
                           @Value("${police.api.base-url}") String baseUrl,
                           @Value("${police.api.service-key:}") String serviceKey,
                           @Value("${police.api.enabled:false}") boolean apiEnabled) {
        this.restTemplate = restTemplate;
        this.baseUrl = baseUrl;
        String key = serviceKey == null ? "" : serviceKey.trim();
        this.encodedKey = key.contains("%") ? key : URLEncoder.encode(key, StandardCharsets.UTF_8);
        this.decodedKey = URLDecoder.decode(encodedKey, StandardCharsets.UTF_8);
        this.enabled = apiEnabled && !key.isEmpty();
        if (!this.enabled) {
            logger.warn("Police API 호출이 비활성화되었습니다. 저장된 데이터만 사용합니다.");
        }
    }

    public boolean isEnabled() {
        return enabled;
    }

    /**
     * 기간·페이지로 목록을 조회한다.
     *
     * @param path         오퍼레이션 경로 (예: /LosPtfundInfoInqireService/getPtLosfundInfoAccToClAreaPd)
     * @param responseType 정상 응답({@code <response>})을 받을 타입
     */
    public <R extends PoliceApiResponse> R fetchList(String path, LocalDate startYmd, LocalDate endYmd,
                                                     int pageNo, int numOfRows, Class<R> responseType) {
        if (!enabled) {
            throw new IllegalStateException("Police API 가 꺼져 있다");
        }
        String url = baseUrl + path
            + "?serviceKey=" + encodedKey
            + "&START_YMD=" + startYmd.format(DateTimeFormatter.BASIC_ISO_DATE)
            + "&END_YMD=" + endYmd.format(DateTimeFormatter.BASIC_ISO_DATE)
            + "&pageNo=" + pageNo
            + "&numOfRows=" + numOfRows;
        String maskedUrl = mask(url);
        logger.debug("GET {}", maskedUrl);

        byte[] body = get(url, maskedUrl, responseType);
        Object parsed = parse(body, maskedUrl, responseType);
        if (parsed instanceof PoliceApiErrorResponse error) {
            throw rejected(maskedUrl, error);
        }
        R response = responseType.cast(parsed);
        if (!"00".equals(response.getResultCode())) {
            throw new ItemSourceRejectedException(
                "경찰청 API가 거부함: resultCode=" + response.getResultCode() + " " + response.getResultMsg() + " (" + maskedUrl + ")");
        }
        return response;
    }

    /**
     * XML 을 명시해 요청한다. Accept 에 application/json 이 섞이면 게이트웨이가 거부 응답을 JSON 으로 준다.
     * 본문은 바이트로 받아 파서가 선언된 인코딩으로 읽게 한다(Content-Type 에 charset 이 없어도 한글이 깨지지 않는다).
     */
    private byte[] get(String url, String maskedUrl, Class<?> responseType) {
        try {
            RequestEntity<Void> request =
                RequestEntity.get(URI.create(url)).accept(MediaType.APPLICATION_XML, MediaType.TEXT_XML).build();
            byte[] body = restTemplate.exchange(request, byte[].class).getBody();
            body = body == null ? new byte[0] : body;
            if (logger.isDebugEnabled()) {
                logger.debug("[경찰청 응답 원문] {}", mask(new String(body, StandardCharsets.UTF_8)));
            }
            return body;
        } catch (HttpStatusCodeException e) {
            // 게이트웨이가 4xx/5xx 와 함께 거부 응답을 줄 때도 거부로 다룬다.
            if (tryParse(e.getResponseBodyAsByteArray(), responseType) instanceof PoliceApiErrorResponse error) {
                throw rejected(maskedUrl, error);
            }
            throw new PoliceApiException("HTTP " + e.getStatusCode().value() + " (" + maskedUrl + "): " + head(e.getResponseBodyAsByteArray()));
        } catch (RestClientException | IllegalArgumentException e) {
            // 예외 메시지에 키가 든 URL 이 섞일 수 있으므로(URI.create 실패 포함) 원인 예외를 붙이지 않고 가려서 옮긴다.
            throw new PoliceApiException(e.getClass().getSimpleName() + ": " + mask(e.getMessage()) + " (" + maskedUrl + ")");
        }
    }

    private Object parse(byte[] body, String maskedUrl, Class<?> responseType) {
        try {
            return jaxbContext(responseType).createUnmarshaller().unmarshal(new ByteArrayInputStream(body));
        } catch (JAXBException e) {
            String reason = e.getLinkedException() != null ? e.getLinkedException().getMessage() : e.getMessage();
            throw new PoliceApiException("응답을 해석하지 못함 (" + maskedUrl + "): " + mask(reason) + " / 본문: " + head(body));
        }
    }

    /** 오류 메시지에 붙일 본문 앞부분(키는 가린다). */
    private String head(byte[] body) {
        String text = new String(body, StandardCharsets.UTF_8).trim();
        return mask(text.length() > 300 ? text.substring(0, 300) + "..." : text);
    }

    private Object tryParse(byte[] body, Class<?> responseType) {
        try {
            return jaxbContext(responseType).createUnmarshaller().unmarshal(new ByteArrayInputStream(body));
        } catch (JAXBException e) {
            return null;
        }
    }

    /** 정상 응답 타입과 거부 응답을 함께 아는 컨텍스트. 루트 요소로 어느 쪽인지 갈린다. */
    private JAXBContext jaxbContext(Class<?> responseType) throws JAXBException {
        JAXBContext context = jaxbContexts.get(responseType);
        if (context == null) {
            context = JAXBContext.newInstance(responseType, PoliceApiErrorResponse.class);
            jaxbContexts.put(responseType, context);
        }
        return context;
    }

    private ItemSourceRejectedException rejected(String maskedUrl, PoliceApiErrorResponse error) {
        return new ItemSourceRejectedException("경찰청 API가 거부함: " + error.describe() + " (" + maskedUrl + ")");
    }

    String mask(String text) {
        if (text == null || encodedKey.isEmpty()) {
            return text;
        }
        return text.replace(encodedKey, MASK).replace(decodedKey, MASK);
    }

    /** 전송 실패나 해석할 수 없는 응답. 재시도할 수 있다. */
    public static class PoliceApiException extends RuntimeException {
        public PoliceApiException(String message) {
            super(message);
        }
    }
}
