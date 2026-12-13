package com.findit.server.infrastructure.police;

import com.findit.server.application.collection.DaySyncService;
import com.findit.server.application.collection.FoundItemSink;
import com.findit.server.application.collection.ItemKind;
import com.findit.server.application.collection.LostItemSink;
import com.findit.server.application.collection.SourceFeed;
import com.findit.server.application.collection.SourceRegistry;
import com.findit.server.application.collection.SyncDay;
import com.findit.server.application.collection.SyncDay.Status;
import com.findit.server.domain.founditem.FoundDate;
import com.findit.server.domain.founditem.FoundItem;
import com.findit.server.domain.founditem.FoundItemId;
import com.findit.server.domain.shared.ItemCategory;
import com.findit.server.domain.shared.ItemName;
import com.findit.server.domain.shared.LocationName;
import com.findit.server.infrastructure.persistence.collection.SyncDayRepository;
import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import static com.findit.server.infrastructure.police.GyeonggiPoliceFetchersTest.KEY;
import static com.findit.server.infrastructure.police.GyeonggiPoliceFetchersTest.fixture;
import static com.findit.server.infrastructure.police.GyeonggiPoliceFetchersTest.fixtureBytes;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/**
 * police-gg 수집기를 실제 수집 루프와 저장소(PostgreSQL)에 물려 하루치 결과를 확인한다.
 * 저장소를 테스트끼리 함께 쓰므로 테스트마다 날짜와 물품 ID 를 달리한다.
 */
@SpringBootTest
@ActiveProfiles("test")
@ExtendWith(OutputCaptureExtension.class)
class GyeonggiPoliceSyncTest {

    private static final String SOURCE = GyeonggiPoliceFetchers.SOURCE;

    @Autowired
    FoundItemSink foundSink;
    @Autowired
    LostItemSink lostSink;
    @Autowired
    SyncDayRepository syncDays;
    @Autowired
    JdbcTemplate jdbc;

    private final RestTemplate restTemplate = new RestTemplate();
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(restTemplate).build();
    private final GyeonggiPoliceFetchers fetchers = GyeonggiPoliceFetchersTest.fetchers(restTemplate, KEY);

    @Test
    void 하루_250건은_한_번에_받는다() {
        LocalDate day = LocalDate.of(2025, 3, 1);
        respond(day, 1, foundPage(day, 250, 0, 250));

        foundRunner().sync(List.of(day));

        server.verify();
        SyncDay result = syncDays.find(SOURCE, ItemKind.FOUND, day).orElseThrow();
        assertThat(result.status()).isEqualTo(Status.DONE);
        assertThat(result.fetched()).isEqualTo(250);
        assertThat(result.totalCount()).isEqualTo(250);
        assertThat(countFound(day)).isEqualTo(250);
    }

    @Test
    void 하루_2050건은_1000건씩_3페이지로_받는다() {
        LocalDate day = LocalDate.of(2025, 3, 5);
        respond(day, 1, foundPage(day, 2050, 0, 1000));
        respond(day, 2, foundPage(day, 2050, 1000, 1000));
        respond(day, 3, foundPage(day, 2050, 2000, 50));

        foundRunner().sync(List.of(day));

        server.verify();
        SyncDay result = syncDays.find(SOURCE, ItemKind.FOUND, day).orElseThrow();
        assertThat(result.status()).isEqualTo(Status.DONE);
        assertThat(result.fetched()).isEqualTo(2050);
        assertThat(result.totalCount()).isEqualTo(2050);
        assertThat(countFound(day)).isEqualTo(2050);
    }

    @Test
    void 같은_ID를_police_출처가_먼저_저장했으면_그_행이_유지된다() throws IOException {
        LocalDate day = LocalDate.of(2026, 12, 10);
        foundSink.save("police", List.of(FoundItem.create(FoundItemId.of("F2026121100003508"), ItemName.of("경찰청 원본 물품"),
            ItemCategory.of("휴대폰 > 삼성휴대폰"), FoundDate.of(day), LocationName.of("퇴촌파출소"), null, null, null, "1")));
        respond(day, 1, fixture("found-page.xml").replace("<list_total_count>209<", "<list_total_count>6<"));

        foundRunner().sync(List.of(day));

        assertThat(jdbc.queryForList("SELECT source, fd_prdt_nm FROM found_items WHERE atc_id = 'F2026121100003508'"))
            .singleElement()
            .satisfies(row -> {
                assertThat(row.get("source")).isEqualTo("police");
                assertThat(row.get("fd_prdt_nm")).isEqualTo("경찰청 원본 물품");
            });
        // 원본 6행 중 같은 MANAGE_ID 가 셋인 습득 건은 한 행이 되고, police 가 가진 한 건은 빠진다.
        assertThat(jdbc.queryForList("SELECT atc_id FROM found_items WHERE source = ? AND fd_ymd = ? ORDER BY atc_id",
            String.class, SOURCE, ymd(day)))
            .containsExactly("F2026121100001885", "F2026121100003471", "F2026121100004059");
        SyncDay result = syncDays.find(SOURCE, ItemKind.FOUND, day).orElseThrow();
        assertThat(result.status()).isEqualTo(Status.DONE);
        assertThat(result.fetched()).isEqualTo(6);
    }

    @Test
    void 차단_페이지는_실패로_기록되고_로그에_사유가_남지만_키는_남지_않는다(CapturedOutput output) throws IOException {
        LocalDate day = LocalDate.of(2025, 3, 2);
        server.expect(requestTo(containsString("ACQUSTN_DE=" + ymd(day))))
            .andRespond(withSuccess(fixtureBytes("blocked.html"), MediaType.TEXT_HTML));

        foundRunner().sync(List.of(day));

        server.verify();
        SyncDay result = syncDays.find(SOURCE, ItemKind.FOUND, day).orElseThrow();
        assertThat(result.status()).isEqualTo(Status.FAILED);
        assertThat(result.totalCount()).isNull();
        assertThat(output).contains("보안 정책에 의해 차단").doesNotContain(KEY);
    }

    @Test
    void 오류_코드는_다시_시도하지_않고_실패로_기록된다(CapturedOutput output) throws IOException {
        LocalDate day = LocalDate.of(2025, 3, 3);
        respond(day, 1, fixture("invalid-key.xml"));

        foundRunner().sync(List.of(day));

        server.verify();
        assertThat(syncDays.find(SOURCE, ItemKind.FOUND, day).orElseThrow().status()).isEqualTo(Status.FAILED);
        assertThat(output).contains("ERROR-290").doesNotContain(KEY);
    }

    @Test
    void 데이터가_없는_날은_0건으로_끝난다() throws IOException {
        LocalDate day = LocalDate.of(2025, 3, 4);
        respond(day, 1, fixture("no-data.xml"));

        foundRunner().sync(List.of(day));

        SyncDay result = syncDays.find(SOURCE, ItemKind.FOUND, day).orElseThrow();
        assertThat(result.status()).isEqualTo(Status.DONE);
        assertThat(result.fetched()).isZero();
        assertThat(result.totalCount()).isZero();
    }

    @Test
    void 분실물을_lost_items에_출처와_함께_저장한다() throws IOException {
        LocalDate day = LocalDate.of(2026, 12, 10);
        server.expect(requestTo(containsString("/LsThngInq?")))
            .andRespond(withSuccess(fixture("lost-page.xml").replace("<list_total_count>140<", "<list_total_count>3<"),
                MediaType.APPLICATION_XML));
        SourceFeed<?> feed = new SourceFeed<>(SOURCE, fetchers::isEnabled, fetchers.lost(), lostSink);

        new DaySyncService(new SourceRegistry(List.of(feed)), syncDays, 0).sync(List.of(day));

        SyncDay result = syncDays.find(SOURCE, ItemKind.LOST, day).orElseThrow();
        assertThat(result.status()).isEqualTo(Status.DONE);
        assertThat(result.fetched()).isEqualTo(3);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM lost_items WHERE source = ? AND lst_ymd = ?",
            Integer.class, SOURCE, ymd(day))).isEqualTo(3);
    }

    private DaySyncService foundRunner() {
        SourceFeed<FoundItem> feed = new SourceFeed<>(SOURCE, fetchers::isEnabled, fetchers.found(), foundSink);
        return new DaySyncService(new SourceRegistry(List.of(feed)), syncDays, 0);
    }

    private void respond(LocalDate day, int pIndex, String body) {
        server.expect(requestTo(allOf(containsString("pIndex=" + pIndex + "&pSize=1000&"), containsString("ACQUSTN_DE=" + ymd(day)))))
            .andRespond(withSuccess(body, MediaType.APPLICATION_XML));
    }

    /** 실제 응답 꼴의 습득물 페이지. 물품 ID 는 날짜와 순번으로 만든다. */
    private static String foundPage(LocalDate day, int total, int from, int count) {
        StringBuilder xml = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<AcqustnThngInq><head><list_total_count>")
            .append(total)
            .append("</list_total_count><RESULT><CODE>INFO-000</CODE><MESSAGE>정상 처리되었습니다.</MESSAGE></RESULT>")
            .append("<api_version>1.0v</api_version></head>");
        for (int i = from; i < from + count; i++) {
            xml.append("<row><MANAGE_ID>F").append(ymd(day)).append(String.format("%08d", i)).append("</MANAGE_ID>")
                .append("<COLOR_NM>블랙(검정)</COLOR_NM><CUSTODY_PLC>수원중부경찰서</CUSTODY_PLC>")
                .append("<ACQUSTN_THNG_PHOTO_URL>https://minwon24.police.go.kr/images/sub/img02_no_img.gif</ACQUSTN_THNG_PHOTO_URL>")
                .append("<THNG_DTLS>카드지갑</THNG_DTLS><NOTI_CONT>카드지갑(블랙(검정)색)을 습득하여 보관하고 있습니다.</NOTI_CONT>")
                .append("<ACQUSTN_ID>1</ACQUSTN_ID><ACQUSTN_DE>").append(ymd(day)).append("</ACQUSTN_DE>")
                .append("<THNG_CLASS_NM>지갑 &gt; 남성용 지갑</THNG_CLASS_NM><SN_ID>").append(i + 1).append("</SN_ID></row>");
        }
        return xml.append("</AcqustnThngInq>").toString();
    }

    private int countFound(LocalDate day) {
        return jdbc.queryForObject("SELECT count(*) FROM found_items WHERE source = ? AND fd_ymd = ?", Integer.class, SOURCE, ymd(day));
    }

    private static String ymd(LocalDate day) {
        return day.format(DateTimeFormatter.BASIC_ISO_DATE);
    }
}
