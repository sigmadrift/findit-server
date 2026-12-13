package com.findit.server.infrastructure.police.client;

import com.findit.server.application.collection.DayPage;
import com.findit.server.application.collection.ItemSourceRejectedException;
import com.findit.server.domain.founditem.FoundItem;
import com.findit.server.infrastructure.datagokr.DataGoKrClient;
import com.findit.server.infrastructure.openapi.OpenApiCallException;
import com.findit.server.infrastructure.police.PoliceDayFetchers;
import com.findit.server.infrastructure.police.dto.PoliceApiFoundItemResponse;
import com.findit.server.infrastructure.police.mapper.FoundItemMapper;
import com.findit.server.infrastructure.police.mapper.LostItemMapper;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class PoliceApiClientTest {

    private static final String BASE = "http://apis.example/1320000";
    private static final String PORTAL = "/LosPtfundInfoInqireService/getPtLosfundInfoAccToClAreaPd";
    private static final String DECODED_KEY = "secret+key/with==";
    private static final String ENCODED_KEY = "secret%2Bkey%2Fwith%3D%3D";
    private static final LocalDate DAY = LocalDate.of(2026, 12, 11);

    private final RestTemplate restTemplate = new RestTemplate();
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(restTemplate).build();

    private PoliceApiClient client(String key) {
        return new PoliceApiClient(new DataGoKrClient(restTemplate, key), BASE, true);
    }

    private static String fixture(String name) throws IOException {
        return new ClassPathResource("police/" + name).getContentAsString(StandardCharsets.UTF_8);
    }

    @Test
    void 키가_없으면_꺼져_있고_호출하지_않는다() {
        PoliceApiClient client = new PoliceApiClient(new DataGoKrClient(restTemplate, ""), BASE, true);

        assertThat(client.isEnabled()).isFalse();
        assertThatThrownBy(() -> client.fetchList(PORTAL, DAY, DAY, 1, 1, PoliceApiFoundItemResponse.class))
            .isInstanceOf(IllegalStateException.class);
        server.verify();
    }

    @Test
    void 포털기관_응답을_습득물로_정규화한다() throws IOException {
        server.expect(requestTo(allOf(
                containsString(BASE + PORTAL + "?serviceKey=" + ENCODED_KEY),
                containsString("START_YMD=20261211"), containsString("END_YMD=20261211"),
                containsString("pageNo=1"), containsString("numOfRows=100"))))
            .andExpect(header("Accept", allOf(containsString("application/xml"), not(containsString("json")))))
            .andRespond(withSuccess(fixture("portal-found-page.xml"), MediaType.TEXT_XML));
        PoliceDayFetchers fetchers = new PoliceDayFetchers(client(ENCODED_KEY), new FoundItemMapper(), new LostItemMapper());

        DayPage<FoundItem> page = fetchers.found(PORTAL).fetchDay(DAY, 1, 100);

        assertThat(page.totalCount()).isEqualTo(2092);
        assertThat(page.received()).isEqualTo(3);
        assertThat(page.items()).extracting(FoundItem::getAtcId)
            .containsExactly("V0007714L12110014", "V0007714L12110012", "V0007714L12110010");
        FoundItem last = page.items().get(2);
        assertThat(last.getFdPrdtNm()).isEqualTo("수모 검정 남성");
        assertThat(last.getPrdtClNm()).isEqualTo("스포츠용품 > 스포츠용품");
        assertThat(last.getFdYmd()).isEqualTo("20261211");
        assertThat(last.getDepPlace()).isEqualTo("팽성 청담 스포츠센터");
        assertThat(last.getClrNm()).isEqualTo("블랙(검정)");
        assertThat(last.getFdSn()).isEqualTo("1");
        assertThat(last.getFdFilePathImg()).startsWith("https://minwon24.police.go.kr/");
        assertThat(page.items().get(1).getFdPrdtNm()).isEqualTo("비누케이스 투명&흰색 비누 남성");
        server.verify();
    }

    @Test
    void 디코딩된_키도_인코딩해서_보낸다() throws IOException {
        server.expect(requestTo(containsString("serviceKey=" + ENCODED_KEY + "&")))
            .andRespond(withSuccess(fixture("portal-found-page.xml"), MediaType.TEXT_XML));

        client(DECODED_KEY).fetchList(PORTAL, DAY, DAY, 1, 100, PoliceApiFoundItemResponse.class);

        server.verify();
    }

    @Test
    void OpenAPI_ServiceResponse_는_거부로_인식한다() throws IOException {
        server.expect(requestTo(containsString(PORTAL)))
            .andRespond(withSuccess(fixture("openapi-rejected.xml"), MediaType.TEXT_XML));

        assertThatThrownBy(() -> client(ENCODED_KEY).fetchList(PORTAL, DAY, DAY, 1, 100, PoliceApiFoundItemResponse.class))
            .isInstanceOf(ItemSourceRejectedException.class)
            .hasMessageContaining("SERVICE_KEY_IS_NOT_REGISTERED_ERROR")
            .hasMessageContaining("returnReasonCode=30")
            .hasMessageNotContaining(ENCODED_KEY)
            .hasMessageNotContaining(DECODED_KEY);
    }

    @Test
    void HTTP_오류와_함께_온_거부_응답도_거부로_인식한다() throws IOException {
        server.expect(requestTo(containsString(PORTAL)))
            .andRespond(withStatus(HttpStatus.FORBIDDEN).contentType(MediaType.APPLICATION_XML)
                .body(fixture("openapi-rejected.xml")));

        assertThatThrownBy(() -> client(ENCODED_KEY).fetchList(PORTAL, DAY, DAY, 1, 100, PoliceApiFoundItemResponse.class))
            .isInstanceOf(ItemSourceRejectedException.class)
            .hasMessageContaining("SERVICE_KEY_IS_NOT_REGISTERED_ERROR");
    }

    @Test
    void 해석할_수_없는_HTTP_오류는_본문_앞부분을_남긴다() {
        server.expect(requestTo(containsString(PORTAL)))
            .andRespond(withStatus(HttpStatus.FORBIDDEN).contentType(MediaType.APPLICATION_JSON)
                .body("{\"OpenAPI_ServiceResponse\":{\"cmmMsgHeader\":{\"errMsg\":\"SERVICE_KEY_IS_NOT_REGISTERED_ERROR\"}}}"));

        assertThatThrownBy(() -> client(ENCODED_KEY).fetchList(PORTAL, DAY, DAY, 1, 100, PoliceApiFoundItemResponse.class))
            .isInstanceOf(OpenApiCallException.class)
            .hasMessageContaining("HTTP 403")
            .hasMessageContaining("SERVICE_KEY_IS_NOT_REGISTERED_ERROR");
    }

    @Test
    void 전송_실패_메시지에_키가_남지_않는다() {
        server.expect(requestTo(containsString(PORTAL)))
            .andRespond(withException(new IOException("Read timed out")));

        assertThatThrownBy(() -> client(ENCODED_KEY).fetchList(PORTAL, DAY, DAY, 1, 100, PoliceApiFoundItemResponse.class))
            .isInstanceOf(OpenApiCallException.class)
            .hasMessageContaining("Read timed out")
            .hasMessageContaining("serviceKey=***")
            .hasMessageNotContaining(ENCODED_KEY)
            .hasMessageNotContaining(DECODED_KEY)
            .hasNoCause();
    }

    @Test
    void 잘못된_경로로_URL을_만들지_못해도_키가_남지_않는다() {
        assertThatThrownBy(() -> client(ENCODED_KEY).fetchList("/bad path", DAY, DAY, 1, 100, PoliceApiFoundItemResponse.class))
            .isInstanceOf(OpenApiCallException.class)
            .hasMessageNotContaining(ENCODED_KEY)
            .hasMessageNotContaining(DECODED_KEY)
            .hasNoCause();
    }

    @Test
    void 알_수_없는_응답은_빈_목록이_아니라_실패다() {
        server.expect(requestTo(containsString(PORTAL)))
            .andRespond(withSuccess("<html>점검 중</html>", MediaType.TEXT_HTML));

        assertThatThrownBy(() -> client(ENCODED_KEY).fetchList(PORTAL, DAY, DAY, 1, 100, PoliceApiFoundItemResponse.class))
            .isInstanceOf(OpenApiCallException.class)
            .hasMessageContaining("응답을 해석하지 못함");
    }
}
