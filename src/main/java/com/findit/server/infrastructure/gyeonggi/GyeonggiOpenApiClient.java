package com.findit.server.infrastructure.gyeonggi;

import com.findit.server.application.collection.ItemSourceRejectedException;
import com.findit.server.infrastructure.openapi.KeyedGet;
import com.findit.server.infrastructure.openapi.OpenApiCallException;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.xml.sax.SAXException;

/**
 * 경기데이터드림(openapi.gg.go.kr) 오픈 API 호출. 인증키 하나로 모든 서비스를 부른다.
 *
 * <p>정상 응답은 서비스 이름이 루트인 XML 이다. 데이터가 없거나 요청이 잘못되면 {@code <RESULT>} 하나만 온다.</p>
 * <pre>{@code
 * <AcqustnThngInq><head><list_total_count>209</list_total_count>
 *   <RESULT><CODE>INFO-000</CODE><MESSAGE>정상 처리되었습니다.</MESSAGE></RESULT><api_version>1.0v</api_version></head>
 *   <row><MANAGE_ID>..</MANAGE_ID>..</row>..</AcqustnThngInq>
 * <RESULT><CODE>INFO-200</CODE><MESSAGE>해당하는 데이터가 없습니다.</MESSAGE></RESULT>
 * }</pre>
 *
 * <p>INFO-200 은 0건이다. 그 밖의 CODE 와 경기도 보안 장비의 차단 페이지(200, text/html)는 {@link ItemSourceRejectedException},
 * 전송 실패와 해석할 수 없는 응답은 {@link OpenApiCallException}이다. 예외 메시지와 로그에는 키가 들어가지 않는다.</p>
 */
@Component
public class GyeonggiOpenApiClient {

    static final String OK = "INFO-000";
    static final String NO_DATA = "INFO-200";
    /** 차단 페이지는 charset 없는 text/html 이고 본문은 EUC-KR 이다. */
    private static final Charset BLOCK_PAGE_CHARSET = Charset.forName("EUC-KR");
    private static final String BLOCK_PAGE_MARK = "보안 정책에 의해 차단";

    private final KeyedGet http;
    private final String baseUrl;

    public GyeonggiOpenApiClient(RestTemplate restTemplate,
                                 @Value("${gyeonggi.api.base-url:https://openapi.gg.go.kr}") String baseUrl,
                                 @Value("${gyeonggi.api.key:}") String key) {
        this.http = new KeyedGet(restTemplate, key);
        this.baseUrl = baseUrl;
    }

    public boolean hasKey() {
        return http.hasKey();
    }

    /**
     * {@code baseUrl/service?KEY=..&Type=xml&pIndex=..&pSize=..&filter}를 GET 한다.
     *
     * <p>Accept 는 모든 형식으로 둔다. Accept 가 application/xml 이면 서버가 HTTP 500 을 준다(2026-12-13 확인).</p>
     *
     * @param filter 요청인자(인코딩된 형태). 예: {@code ACQUSTN_DE=20261210}
     */
    public GyeonggiPage get(String service, String filter, int pIndex, int pSize) {
        if (!hasKey()) {
            throw new IllegalStateException("경기데이터드림 인증키가 없다");
        }
        String url = baseUrl + "/" + service + "?KEY=" + http.encodedKey()
            + "&Type=xml&pIndex=" + pIndex + "&pSize=" + pSize + "&" + filter;
        KeyedGet.Response response = http.get(url, MediaType.ALL);
        if (response.isError()) {
            throw new OpenApiCallException("HTTP " + response.status() + " (" + response.maskedUrl() + "): " + http.head(response.body()));
        }
        if (MediaType.TEXT_HTML.isCompatibleWith(response.contentType())
            && new String(response.body(), BLOCK_PAGE_CHARSET).contains(BLOCK_PAGE_MARK)) {
            throw new ItemSourceRejectedException(
                "경기데이터드림 API가 거부함: 경기도 보안 장비가 차단함(\"보안 정책에 의해 차단 되었습니다\") (" + response.maskedUrl() + ")");
        }
        return parse(service, response);
    }

    private GyeonggiPage parse(String service, KeyedGet.Response response) {
        Element root = document(response).getDocumentElement();
        Element result = "RESULT".equals(root.getTagName()) ? root : child(child(root, "head"), "RESULT");
        String code = text(child(result, "CODE"));
        if (NO_DATA.equals(code) && root == result) {
            return new GyeonggiPage(0, List.of());
        }
        if (!OK.equals(code) || !service.equals(root.getTagName())) {
            throw new ItemSourceRejectedException(
                "경기데이터드림 API가 거부함: " + code + " " + text(child(result, "MESSAGE")) + " (" + response.maskedUrl() + ")");
        }
        int totalCount;
        try {
            totalCount = Integer.parseInt(text(child(child(root, "head"), "list_total_count")).trim());
        } catch (NumberFormatException e) {
            throw unreadable(response, "list_total_count 가 숫자가 아님");
        }
        List<Map<String, String>> rows = new ArrayList<>();
        for (Node node = root.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element row && "row".equals(row.getTagName())) {
                Map<String, String> fields = new LinkedHashMap<>();
                for (Node field = row.getFirstChild(); field != null; field = field.getNextSibling()) {
                    if (field instanceof Element element) {
                        fields.put(element.getTagName(), element.getTextContent());
                    }
                }
                rows.add(fields);
            }
        }
        return new GyeonggiPage(totalCount, rows);
    }

    private Document document(KeyedGet.Response response) {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            return factory.newDocumentBuilder().parse(new ByteArrayInputStream(response.body()));
        } catch (ParserConfigurationException | SAXException | IOException e) {
            throw unreadable(response, http.mask(e.getMessage()));
        }
    }

    private OpenApiCallException unreadable(KeyedGet.Response response, String reason) {
        return new OpenApiCallException("응답을 해석하지 못함 (" + response.maskedUrl() + "): " + reason + " / 본문: " + http.head(response.body()));
    }

    /** 없으면 null. */
    private static Element child(Element parent, String name) {
        if (parent == null) {
            return null;
        }
        for (Node node = parent.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element element && name.equals(element.getTagName())) {
                return element;
            }
        }
        return null;
    }

    private static String text(Element element) {
        return element == null ? "" : element.getTextContent();
    }
}
