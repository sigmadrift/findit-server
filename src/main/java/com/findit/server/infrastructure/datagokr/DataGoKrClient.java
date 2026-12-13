package com.findit.server.infrastructure.datagokr;

import com.findit.server.application.collection.ItemSourceRejectedException;
import com.findit.server.infrastructure.openapi.KeyedGet;
import com.findit.server.infrastructure.openapi.OpenApiCallException;
import jakarta.xml.bind.JAXBContext;
import jakarta.xml.bind.JAXBException;
import java.io.ByteArrayInputStream;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

/**
 * 공공데이터포털(apis.data.go.kr) XML API 호출. 서비스 키는 기관과 무관한 포털 계정 키 하나다.
 *
 * <p>실패는 예외로 알린다. 게이트웨이가 요청을 거부하거나 resultCode 가 00 이 아니면 {@link ItemSourceRejectedException},
 * 전송·파싱 실패는 {@link OpenApiCallException}이다. 예외 메시지와 로그에는 서비스 키가 들어가지 않는다.</p>
 */
@Component
public class DataGoKrClient {

    private final KeyedGet http;
    private final Map<Class<?>, JAXBContext> jaxbContexts = new ConcurrentHashMap<>();

    /** 포털이 주는 "Encoding" 키와 "Decoding" 키를 모두 받는다. */
    public DataGoKrClient(RestTemplate restTemplate, @Value("${police.api.service-key:}") String serviceKey) {
        this.http = new KeyedGet(restTemplate, serviceKey);
    }

    public boolean hasKey() {
        return http.hasKey();
    }

    /**
     * {@code endpoint?serviceKey=..&query}를 GET 한다.
     *
     * <p>XML 을 명시해 요청한다. Accept 에 application/json 이 섞이면 게이트웨이가 거부 응답을 JSON 으로 준다.
     * 본문은 바이트로 받아 파서가 선언된 인코딩으로 읽게 한다(Content-Type 에 charset 이 없어도 한글이 깨지지 않는다).</p>
     *
     * @param query        키를 뺀 나머지 요청 변수(인코딩된 형태)
     * @param responseType 정상 응답을 받을 타입
     */
    public <R extends DataGoKrResponse> R get(String endpoint, String query, Class<R> responseType) {
        if (!hasKey()) {
            throw new IllegalStateException("공공데이터포털 서비스 키가 없다");
        }
        KeyedGet.Response response =
            http.get(endpoint + "?serviceKey=" + http.encodedKey() + "&" + query, MediaType.APPLICATION_XML, MediaType.TEXT_XML);
        String maskedUrl = response.maskedUrl();
        if (response.isError()) {
            // 게이트웨이가 4xx/5xx 와 함께 거부 응답을 줄 때도 거부로 다룬다.
            if (tryParse(response.body(), responseType) instanceof DataGoKrErrorResponse error) {
                throw rejected(maskedUrl, error);
            }
            throw new OpenApiCallException("HTTP " + response.status() + " (" + maskedUrl + "): " + http.head(response.body()));
        }

        Object parsed = parse(response.body(), maskedUrl, responseType);
        if (parsed instanceof DataGoKrErrorResponse error) {
            throw rejected(maskedUrl, error);
        }
        R result = responseType.cast(parsed);
        if (!"00".equals(result.getResultCode())) {
            throw new ItemSourceRejectedException(
                "공공데이터포털 API가 거부함: resultCode=" + result.getResultCode() + " " + result.getResultMsg() + " (" + maskedUrl + ")");
        }
        return result;
    }

    private Object parse(byte[] body, String maskedUrl, Class<?> responseType) {
        try {
            return jaxbContext(responseType).createUnmarshaller().unmarshal(new ByteArrayInputStream(body));
        } catch (JAXBException e) {
            String reason = e.getLinkedException() != null ? e.getLinkedException().getMessage() : e.getMessage();
            throw new OpenApiCallException("응답을 해석하지 못함 (" + maskedUrl + "): " + http.mask(reason) + " / 본문: " + http.head(body));
        }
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
}
