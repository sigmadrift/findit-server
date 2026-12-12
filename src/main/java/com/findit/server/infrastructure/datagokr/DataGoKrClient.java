package com.findit.server.infrastructure.datagokr;

import com.findit.server.application.collection.ItemSourceRejectedException;
import jakarta.xml.bind.JAXBContext;
import jakarta.xml.bind.JAXBException;
import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.RequestEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

/**
 * 공공데이터포털(apis.data.go.kr) XML API 호출. 서비스 키는 기관과 무관한 포털 계정 키 하나다.
 *
 * <p>실패는 예외로 알린다. 게이트웨이가 요청을 거부하거나 resultCode 가 00 이 아니면 {@link ItemSourceRejectedException},
 * 전송·파싱 실패는 {@link DataGoKrException}이다. 예외 메시지와 로그에는 서비스 키가 들어가지 않는다.</p>
 */
@Component
public class DataGoKrClient {

    private static final Logger logger = LoggerFactory.getLogger(DataGoKrClient.class);
    private static final String MASK = "***";

    private final RestTemplate restTemplate;
    /** URL 에 그대로 붙일 수 있게 인코딩된 키. 포털이 주는 "Encoding" 키와 "Decoding" 키를 모두 받는다. */
    private final String encodedKey;
    private final String decodedKey;
    private final Map<Class<?>, JAXBContext> jaxbContexts = new ConcurrentHashMap<>();

    public DataGoKrClient(RestTemplate restTemplate, @Value("${police.api.service-key:}") String serviceKey) {
        this.restTemplate = restTemplate;
        String key = serviceKey == null ? "" : serviceKey.trim();
        this.encodedKey = key.contains("%") ? key : URLEncoder.encode(key, StandardCharsets.UTF_8);
        this.decodedKey = URLDecoder.decode(encodedKey, StandardCharsets.UTF_8);
    }

    public boolean hasKey() {
        return !encodedKey.isEmpty();
    }

    /**
     * {@code endpoint?serviceKey=..&query}를 GET 한다.
     *
     * @param query        키를 뺀 나머지 요청 변수(인코딩된 형태)
     * @param responseType 정상 응답을 받을 타입
     */
    public <R extends DataGoKrResponse> R get(String endpoint, String query, Class<R> responseType) {
        if (!hasKey()) {
            throw new IllegalStateException("공공데이터포털 서비스 키가 없다");
        }
        String url = endpoint + "?serviceKey=" + encodedKey + "&" + query;
        String maskedUrl = mask(url);
        logger.debug("GET {}", maskedUrl);

        byte[] body = fetch(url, maskedUrl, responseType);
        Object parsed = parse(body, maskedUrl, responseType);
        if (parsed instanceof DataGoKrErrorResponse error) {
            throw rejected(maskedUrl, error);
        }
        R response = responseType.cast(parsed);
        if (!"00".equals(response.getResultCode())) {
            throw new ItemSourceRejectedException(
                "공공데이터포털 API가 거부함: resultCode=" + response.getResultCode() + " " + response.getResultMsg() + " (" + maskedUrl + ")");
        }
        return response;
    }

    /**
     * XML 을 명시해 요청한다. Accept 에 application/json 이 섞이면 게이트웨이가 거부 응답을 JSON 으로 준다.
     * 본문은 바이트로 받아 파서가 선언된 인코딩으로 읽게 한다(Content-Type 에 charset 이 없어도 한글이 깨지지 않는다).
     */
    private byte[] fetch(String url, String maskedUrl, Class<?> responseType) {
        try {
            RequestEntity<Void> request =
                RequestEntity.get(URI.create(url)).accept(MediaType.APPLICATION_XML, MediaType.TEXT_XML).build();
            byte[] body = restTemplate.exchange(request, byte[].class).getBody();
            body = body == null ? new byte[0] : body;
            if (logger.isDebugEnabled()) {
                logger.debug("[응답 원문] {}", mask(new String(body, StandardCharsets.UTF_8)));
            }
            return body;
        } catch (HttpStatusCodeException e) {
            // 게이트웨이가 4xx/5xx 와 함께 거부 응답을 줄 때도 거부로 다룬다.
            if (tryParse(e.getResponseBodyAsByteArray(), responseType) instanceof DataGoKrErrorResponse error) {
                throw rejected(maskedUrl, error);
            }
            throw new DataGoKrException("HTTP " + e.getStatusCode().value() + " (" + maskedUrl + "): " + head(e.getResponseBodyAsByteArray()));
        } catch (RestClientException | IllegalArgumentException e) {
            // 예외 메시지에 키가 든 URL 이 섞일 수 있으므로(URI.create 실패 포함) 원인 예외를 붙이지 않고 가려서 옮긴다.
            throw new DataGoKrException(e.getClass().getSimpleName() + ": " + mask(e.getMessage()) + " (" + maskedUrl + ")");
        }
    }

    private Object parse(byte[] body, String maskedUrl, Class<?> responseType) {
        try {
            return jaxbContext(responseType).createUnmarshaller().unmarshal(new ByteArrayInputStream(body));
        } catch (JAXBException e) {
            String reason = e.getLinkedException() != null ? e.getLinkedException().getMessage() : e.getMessage();
            throw new DataGoKrException("응답을 해석하지 못함 (" + maskedUrl + "): " + mask(reason) + " / 본문: " + head(body));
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
            context = JAXBContext.newInstance(responseType, DataGoKrErrorResponse.class);
            jaxbContexts.put(responseType, context);
        }
        return context;
    }

    private ItemSourceRejectedException rejected(String maskedUrl, DataGoKrErrorResponse error) {
        return new ItemSourceRejectedException("공공데이터포털 API가 거부함: " + error.describe() + " (" + maskedUrl + ")");
    }

    String mask(String text) {
        if (text == null || encodedKey.isEmpty()) {
            return text;
        }
        return text.replace(encodedKey, MASK).replace(decodedKey, MASK);
    }

    /** 전송 실패나 해석할 수 없는 응답. 재시도할 수 있다. */
    public static class DataGoKrException extends RuntimeException {
        public DataGoKrException(String message) {
            super(message);
        }
    }
}
