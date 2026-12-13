package com.findit.server.infrastructure.openapi;

import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.RequestEntity;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

/**
 * 인증키를 쿼리 문자열에 싣는 오픈 API 의 GET. 응답을 해석하지 않고 상태와 본문만 돌려준다.
 *
 * <p>로그와 예외 메시지에서 키를 가린다. 키는 URL 인코딩된 것과 디코딩된 것을 모두 받는다.</p>
 */
public final class KeyedGet {

    private static final Logger logger = LoggerFactory.getLogger(KeyedGet.class);
    private static final String MASK = "***";

    private final RestTemplate restTemplate;
    private final String encodedKey;
    private final String decodedKey;

    public KeyedGet(RestTemplate restTemplate, String key) {
        this.restTemplate = restTemplate;
        String trimmed = key == null ? "" : key.trim();
        this.encodedKey = trimmed.contains("%") ? trimmed : URLEncoder.encode(trimmed, StandardCharsets.UTF_8);
        this.decodedKey = URLDecoder.decode(encodedKey, StandardCharsets.UTF_8);
    }

    public boolean hasKey() {
        return !encodedKey.isEmpty();
    }

    /** URL 에 그대로 붙일 수 있게 인코딩된 키. */
    public String encodedKey() {
        return encodedKey;
    }

    /**
     * 본문은 바이트로 받아 해석하는 쪽이 인코딩을 정하게 한다. 4xx/5xx 도 예외 없이 돌려준다.
     *
     * @throws OpenApiCallException 전송 실패나 URL 을 만들지 못한 경우
     */
    public Response get(String url, MediaType... accept) {
        String maskedUrl = mask(url);
        logger.debug("GET {}", maskedUrl);
        try {
            RequestEntity<Void> request = RequestEntity.get(URI.create(url)).accept(accept).build();
            ResponseEntity<byte[]> entity = restTemplate.exchange(request, byte[].class);
            Response response = new Response(entity.getStatusCode().value(), entity.getHeaders().getContentType(),
                entity.getBody() == null ? new byte[0] : entity.getBody(), maskedUrl);
            if (logger.isDebugEnabled()) {
                logger.debug("[응답 원문] {}", mask(new String(response.body(), StandardCharsets.UTF_8)));
            }
            return response;
        } catch (HttpStatusCodeException e) {
            return new Response(e.getStatusCode().value(), e.getResponseHeaders() == null ? null : e.getResponseHeaders().getContentType(),
                e.getResponseBodyAsByteArray(), maskedUrl);
        } catch (RestClientException | IllegalArgumentException e) {
            // 예외 메시지에 키가 든 URL 이 섞일 수 있으므로(URI.create 실패 포함) 원인 예외를 붙이지 않고 가려서 옮긴다.
            throw new OpenApiCallException(e.getClass().getSimpleName() + ": " + mask(e.getMessage()) + " (" + maskedUrl + ")");
        }
    }

    public String mask(String text) {
        if (text == null || encodedKey.isEmpty()) {
            return text;
        }
        return text.replace(encodedKey, MASK).replace(decodedKey, MASK);
    }

    /** 오류 메시지에 붙일 본문 앞부분(키는 가린다). */
    public String head(byte[] body) {
        String text = new String(body, StandardCharsets.UTF_8).trim();
        return mask(text.length() > 300 ? text.substring(0, 300) + "..." : text);
    }

    /**
     * @param contentType 응답에 없으면 null
     * @param maskedUrl   키를 가린 요청 URL. 예외 메시지에 붙인다.
     */
    public record Response(int status, MediaType contentType, byte[] body, String maskedUrl) {

        public boolean isError() {
            return status >= 400;
        }
    }
}
