package com.findit.server.infrastructure.police;

import com.findit.server.application.collection.DayPage;
import com.findit.server.application.collection.ItemSourceRejectedException;
import com.findit.server.domain.founditem.FoundItem;
import com.findit.server.domain.lostitem.LostItem;
import com.findit.server.infrastructure.gyeonggi.GyeonggiOpenApiClient;
import com.findit.server.infrastructure.openapi.OpenApiCallException;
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
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class GyeonggiPoliceFetchersTest {

    static final String BASE = "https://openapi.example";
    static final String KEY = "0123456789abcdef0123456789abcdef";
    private static final LocalDate DAY = LocalDate.of(2026, 12, 10);

    private final RestTemplate restTemplate = new RestTemplate();
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(restTemplate).build();
    private final GyeonggiPoliceFetchers fetchers = fetchers(restTemplate, KEY);

    static GyeonggiPoliceFetchers fetchers(RestTemplate restTemplate, String key) {
        return new GyeonggiPoliceFetchers(new GyeonggiOpenApiClient(restTemplate, BASE, key),
            new FoundItemMapper(), new LostItemMapper());
    }

    static String fixture(String name) throws IOException {
        return new ClassPathResource("gyeonggi/" + name).getContentAsString(StandardCharsets.UTF_8);
    }

    static byte[] fixtureBytes(String name) throws IOException {
        return new ClassPathResource("gyeonggi/" + name).getContentAsByteArray();
    }

    private DayPage<FoundItem> fetchFound(String body) {
        server.expect(requestTo(containsString("/AcqustnThngInq?")))
            .andRespond(withSuccess(body, MediaType.APPLICATION_XML));
        return fetchers.found().fetchDay(DAY, 1, 100);
    }

    @Test
    void 습득물은_취득일자_하루를_최대_페이지_크기로_요청하고_Accept에_xml을_넣지_않는다() throws IOException {
        // Accept 가 application/xml 이면 실제 서버가 HTTP 500 을 준다. 페이지를 나누면 순서가 바뀌어 행이 빠지므로 1000건씩 받는다.
        server.expect(requestTo(BASE + "/AcqustnThngInq?KEY=" + KEY + "&Type=xml&pIndex=2&pSize=1000&ACQUSTN_DE=20261210"))
            .andExpect(header("Accept", not(containsString("xml"))))
            .andRespond(withSuccess(fixture("found-page.xml"), MediaType.APPLICATION_XML));

        fetchers.found().fetchDay(DAY, 2, 100);

        server.verify();
    }

    @Test
    void 습득물_행을_경찰청_습득물과_같은_모양으로_정규화한다() throws IOException {
        DayPage<FoundItem> page = fetchFound(fixture("found-page.xml"));

        assertThat(page.received()).isEqualTo(6);
        assertThat(page.totalCount()).isEqualTo(209);
        assertThat(page.goneIds()).isEmpty();
        assertThat(page.items()).hasSize(6).allSatisfy(item -> assertThat(item.getFdYmd()).isEqualTo("20261210"));
        FoundItem withPhoto = page.items().get(2);
        assertThat(withPhoto.getAtcId()).isEqualTo("F2026121100003508");
        assertThat(withPhoto.getFdSn()).isEqualTo("1");
        assertThat(withPhoto.getFdPrdtNm()).isEqualTo("갤럭시 핸드폰, 농협신용카드");
        assertThat(withPhoto.getFdSbjt()).isEqualTo("갤럭시 핸드폰, 농협신용카드(화이트(흰)색)을 습득하여 보관하고 있습니다.");
        assertThat(withPhoto.getPrdtClNm()).isEqualTo("휴대폰 > 삼성휴대폰");
        assertThat(withPhoto.getClrNm()).isEqualTo("화이트(흰)");
        assertThat(withPhoto.getDepPlace()).isEqualTo("퇴촌파출소");
        assertThat(withPhoto.getFdFilePathImg()).isEqualTo(
            "https://minwon24.police.go.kr/lost112/find/getOpenapiAttachFileImage/F2026121100003508/1/C2026121100538765/1.do");
        // 한 습득 건의 둘째 물품: fdSn 은 ACQUSTN_ID 다.
        assertThat(page.items().get(0).getAtcId()).isEqualTo("F2026121100004059");
        assertThat(page.items().get(0).getFdSn()).isEqualTo("2");
        assertThat(page.items().get(0).getPrdtClNm()).isEqualTo("현금 > 현금");
    }

    @Test
    void 분실물은_분실일자_하루를_요청하고_경찰청_분실물과_같은_모양으로_정규화한다() throws IOException {
        server.expect(requestTo(BASE + "/LsThngInq?KEY=" + KEY + "&Type=xml&pIndex=1&pSize=1000&LS_DE=20261210"))
            .andRespond(withSuccess(fixture("lost-page.xml"), MediaType.APPLICATION_XML));

        DayPage<LostItem> page = fetchers.lost().fetchDay(DAY, 1, 100);

        assertThat(page.received()).isEqualTo(3);
        assertThat(page.totalCount()).isEqualTo(140);
        LostItem first = page.items().get(0);
        assertThat(first.getAtcId()).isEqualTo("L2026121100001135");
        assertThat(first.getLstPrdtNm()).isEqualTo("보테가베네타 카드지갑");
        assertThat(first.getLstSbjt()).isEqualTo("지갑 분실");
        assertThat(first.getLstPlace()).isEqualTo("길거리");
        assertThat(first.getLstYmd()).isEqualTo("20261210");
        assertThat(first.getPrdtClNm()).isEqualTo("지갑 > 남성용 지갑");
        assertThat(first.getRnum()).isEqualTo("83");
    }

    @Test
    void 데이터가_없는_날_INFO_200은_빈_페이지다() throws IOException {
        DayPage<FoundItem> page = fetchFound(fixture("no-data.xml"));

        assertThat(page.received()).isZero();
        assertThat(page.totalCount()).isZero();
        assertThat(page.items()).isEmpty();
    }

    @Test
    void 오류_코드는_거부로_알리고_키를_남기지_않는다() throws IOException {
        assertThatThrownBy(() -> fetchFound(fixture("invalid-key.xml")))
            .isInstanceOf(ItemSourceRejectedException.class)
            .hasMessageContaining("ERROR-290")
            .hasMessageContaining("KEY=***")
            .hasMessageNotContaining(KEY);
    }

    @Test
    void 보안_장비의_차단_페이지는_거부로_알리고_사유를_남긴다() throws IOException {
        server.expect(requestTo(containsString("/AcqustnThngInq?")))
            .andRespond(withSuccess(fixtureBytes("blocked.html"), MediaType.TEXT_HTML));

        assertThatThrownBy(() -> fetchers.found().fetchDay(DAY, 1, 100))
            .isInstanceOf(ItemSourceRejectedException.class)
            .hasMessageContaining("보안 정책에 의해 차단")
            .hasMessageContaining("KEY=***")
            .hasMessageNotContaining(KEY);
    }

    @Test
    void 서버_오류는_다시_시도할_수_있는_실패이고_키를_남기지_않는다() {
        server.expect(requestTo(containsString("/AcqustnThngInq?")))
            .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR).contentType(MediaType.TEXT_HTML)
                .body("<html><h1>HTTP Status 500 – Internal Server Error</h1></html>"));

        assertThatThrownBy(() -> fetchers.found().fetchDay(DAY, 1, 100))
            .isInstanceOf(OpenApiCallException.class)
            .hasMessageContaining("HTTP 500")
            .hasMessageNotContaining(KEY);
    }

    @Test
    void 키가_없으면_꺼져_있다() {
        assertThat(fetchers(restTemplate, "").isEnabled()).isFalse();
        assertThat(fetchers(restTemplate, "  ").isEnabled()).isFalse();
        assertThat(fetchers.isEnabled()).isTrue();
    }
}
