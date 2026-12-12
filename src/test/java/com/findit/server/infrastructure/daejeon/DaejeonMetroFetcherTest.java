package com.findit.server.infrastructure.daejeon;

import com.findit.server.application.collection.DayPage;
import com.findit.server.application.collection.ItemSourceRejectedException;
import com.findit.server.domain.founditem.FoundItem;
import com.findit.server.infrastructure.datagokr.DataGoKrClient;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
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
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class DaejeonMetroFetcherTest {

    static final String URL = "https://apis.example/B554695/LostSVC/getLostList";
    private static final String ENCODED_KEY = "secret%2Bkey%2Fwith%3D%3D";
    private static final String DECODED_KEY = "secret+key/with==";
    private static final LocalDate DAY = LocalDate.of(2026, 12, 11);

    private final RestTemplate restTemplate = new RestTemplate();
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(restTemplate).build();
    private final DaejeonMetroFetcher fetcher = new DaejeonMetroFetcher(new DataGoKrClient(restTemplate, ENCODED_KEY), URL, true);

    static String fixture(String name) throws IOException {
        return new ClassPathResource(name).getContentAsString(StandardCharsets.UTF_8);
    }

    private DayPage<FoundItem> fetch(String body) {
        server.expect(requestTo(containsString(URL + "?serviceKey=")))
            .andRespond(withSuccess(body, MediaType.TEXT_XML));
        return fetcher.fetchDay(DAY, 1, 100);
    }

    @Test
    void 습득일_하루를_sDate와_eDate로_XML로_요청한다() throws IOException {
        server.expect(requestTo(allOf(
                containsString(URL + "?serviceKey=" + ENCODED_KEY + "&"),
                containsString("sDate=20261211"), containsString("eDate=20261211"))))
            .andExpect(header("Accept", allOf(containsString("application/xml"), not(containsString("json")))))
            .andRespond(withSuccess(fixture("daejeon/lost-list.xml"), MediaType.TEXT_XML));

        fetcher.fetchDay(DAY, 1, 100);

        server.verify();
    }

    @Test
    void 보관_중인_물건만_정규화하고_받은_건수는_원본_전체다() throws IOException {
        DayPage<FoundItem> page = fetch(fixture("daejeon/lost-list.xml"));

        assertThat(page.received()).isEqualTo(11);
        assertThat(page.totalCount()).isEqualTo(11);
        assertThat(page.items()).extracting(FoundItem::getFdPrdtNm)
            .containsExactly("서류봉투", "갈색가방", "장우산", "카드지갑", "검정 백팩", "쇼핑백", "장갑");
        assertThat(page.items()).allSatisfy(item -> {
            assertThat(item.getAtcId()).matches("daejeon-metro:[0-9a-f]{16}").hasSize(30);
            assertThat(item.getFdYmd()).isEqualTo("20261211");
            assertThat(item.getPrdtClNm()).isEqualTo("기타물품 > 기타");
            assertThat(item.getFdSbjt()).isEqualTo(item.getFdPrdtNm());
            assertThat(item.getFdFilePathImg()).isNull();
            assertThat(item.getClrNm()).isNull();
            assertThat(item.getFdSn()).isEqualTo("1");
        });
        assertThat(page.items()).extracting(FoundItem::getDepPlace)
            .containsExactly("대전교통공사 판암역", "대전교통공사", "대전교통공사 유실물센터", "대전교통공사 유실물센터",
                "대전교통공사 유실물센터", "대전교통공사 유실물센터", "대전교통공사 유실물센터");
    }

    @Test
    void 이름과_설명에_괄호가_남지_않는다() throws IOException {
        DayPage<FoundItem> page = fetch(fixture("daejeon/lost-list.xml"));

        assertThat(page.items()).allSatisfy(item -> {
            assertThat(item.getFdPrdtNm()).doesNotContain("(", ")", "（", "）", "홍길동", "김철수", "이영희", "김*수", "Hong", "김영수");
            assertThat(item.getFdSbjt()).doesNotContain("(", ")", "（", "）", "홍길동", "김철수", "이영희", "김*수", "Hong", "김영수");
        });
    }

    @Test
    void 인도_폐기_인계된_물건은_지울_ID로_넘기고_같은_키의_보관_중인_물건은_남긴다() throws IOException {
        DayPage<FoundItem> page = fetch(fixture("daejeon/lost-list.xml"));

        assertThat(page.goneIds()).hasSize(3).allMatch(id -> id.matches("daejeon-metro:[0-9a-f]{16}"));
        assertThat(page.goneIds()).doesNotContainAnyElementsOf(page.items().stream().map(FoundItem::getAtcId).toList());
    }

    @Test
    void 같은_물건은_status가_바뀌어도_같은_ID다() throws IOException {
        String before = fixture("daejeon/lost-list.xml");
        String firstId = fetch(before).items().get(0).getAtcId();
        server.reset();

        DayPage<FoundItem> again = fetch(before);
        server.reset();
        DayPage<FoundItem> handedOver = fetch(before.replace("<status>습득</status>", "<status>유실자인도</status>"));

        assertThat(again.items().get(0).getAtcId()).isEqualTo(firstId);
        assertThat(handedOver.goneIds()).contains(firstId);
        assertThat(handedOver.items()).extracting(FoundItem::getAtcId).doesNotContain(firstId);
    }

    @Test
    void 물건이_없는_날은_빈_페이지다() {
        DayPage<FoundItem> page = fetch("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?><response><header>"
            + "<resultCode>00</resultCode><resultMsg>NORMAL SERVICE.</resultMsg></header><body><items/></body></response>");

        assertThat(page.received()).isZero();
        assertThat(page.totalCount()).isZero();
        assertThat(page.items()).isEmpty();
        assertThat(page.goneIds()).isEmpty();
    }

    @Test
    void 거부_응답은_거부로_알리고_키를_남기지_않는다() throws IOException {
        server.expect(requestTo(containsString(URL)))
            .andRespond(withSuccess(fixture("police/openapi-rejected.xml"), MediaType.TEXT_XML));

        assertThatThrownBy(() -> fetcher.fetchDay(DAY, 1, 100))
            .isInstanceOf(ItemSourceRejectedException.class)
            .hasMessageContaining("SERVICE_KEY_IS_NOT_REGISTERED_ERROR")
            .hasMessageContaining("serviceKey=***")
            .hasMessageNotContaining(ENCODED_KEY)
            .hasMessageNotContaining(DECODED_KEY);
    }

    @Test
    void 키가_없거나_꺼져_있으면_수집하지_않는다() {
        assertThat(new DaejeonMetroFetcher(new DataGoKrClient(restTemplate, ""), URL, true).isEnabled()).isFalse();
        assertThat(new DaejeonMetroFetcher(new DataGoKrClient(restTemplate, ENCODED_KEY), URL, false).isEnabled()).isFalse();
        assertThat(fetcher.isEnabled()).isTrue();
    }
}
