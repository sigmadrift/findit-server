package com.findit.server.infrastructure.daejeon;

import com.findit.server.application.collection.DaySyncService;
import com.findit.server.application.collection.FoundItemSink;
import com.findit.server.application.collection.ItemKind;
import com.findit.server.application.collection.SourceFeed;
import com.findit.server.application.collection.SourceRegistry;
import com.findit.server.application.collection.SyncDay;
import com.findit.server.application.collection.SyncDay.Status;
import com.findit.server.domain.founditem.FoundItem;
import com.findit.server.infrastructure.datagokr.DataGoKrClient;
import com.findit.server.infrastructure.persistence.collection.SyncDayRepository;
import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import static com.findit.server.infrastructure.daejeon.DaejeonMetroFetcherTest.URL;
import static com.findit.server.infrastructure.daejeon.DaejeonMetroFetcherTest.fixture;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/**
 * 대전교통공사 수집기를 실제 수집 루프와 저장소(PostgreSQL)에 물려 하루치 결과를 확인한다.
 * 저장소를 테스트끼리 함께 쓰므로 테스트마다 날짜를 달리해 물품 ID 가 겹치지 않게 한다.
 */
@SpringBootTest
@ActiveProfiles("test")
class DaejeonMetroSyncTest {

    private static final String SOURCE = DaejeonMetroFetcher.SOURCE;

    @Autowired
    FoundItemSink foundSink;
    @Autowired
    SyncDayRepository syncDays;
    @Autowired
    JdbcTemplate jdbc;

    private final RestTemplate restTemplate = new RestTemplate();
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(restTemplate).build();
    private final DaejeonMetroFetcher fetcher = new DaejeonMetroFetcher(new DataGoKrClient(restTemplate, "test-key"), URL, true);

    @Test
    void 보관_중이던_물건이_다음_수집에서_유실자인도로_바뀌면_행이_사라진다() throws IOException {
        LocalDate day = LocalDate.of(2026, 11, 1);
        String kept = listFor(day);
        respond(day, kept);
        respond(day, kept.replace("<status>습득</status>", "<status>유실자인도</status>"));
        DaySyncService runner = runner();

        runner.sync(List.of(day));
        String handedOverId = jdbc.queryForObject(
            "SELECT atc_id FROM found_items WHERE source = ? AND fd_ymd = ? AND fd_prdt_nm = '서류봉투'",
            String.class, SOURCE, ymd(day));
        assertThat(countRows(day)).isEqualTo(7);

        runner.sync(List.of(day));

        assertThat(countRows(day)).isEqualTo(6);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM found_items WHERE atc_id = ?", Integer.class, handedOverId)).isZero();
        SyncDay result = syncDays.find(SOURCE, ItemKind.FOUND, day).orElseThrow();
        assertThat(result.status()).isEqualTo(Status.DONE);
        assertThat(result.fetched()).isEqualTo(11);
        assertThat(result.totalCount()).isEqualTo(11);
        server.verify();
    }

    @Test
    void 다른_출처의_행은_같은_ID가_지울_목록에_와도_남는다() throws IOException {
        LocalDate day = LocalDate.of(2026, 11, 2);
        String kept = listFor(day);
        respond(day, kept);
        respond(day, kept.replace("<status>습득</status>", "<status>유실자인도</status>"));
        DaySyncService runner = runner();
        runner.sync(List.of(day));
        String id = jdbc.queryForObject(
            "SELECT atc_id FROM found_items WHERE source = ? AND fd_ymd = ? AND fd_prdt_nm = '서류봉투'",
            String.class, SOURCE, ymd(day));
        // 같은 ID 의 행이 다른 출처 것이라고 하자.
        jdbc.update("UPDATE found_items SET source = 'police-portal' WHERE atc_id = ?", id);

        runner.sync(List.of(day));

        assertThat(jdbc.queryForObject("SELECT source FROM found_items WHERE atc_id = ?", String.class, id))
            .isEqualTo("police-portal");
    }

    @Test
    void 거부_응답은_실패로_기록된다() throws IOException {
        LocalDate day = LocalDate.of(2026, 11, 3);
        respond(day, fixture("police/openapi-rejected.xml"));

        runner().sync(List.of(day));

        SyncDay result = syncDays.find(SOURCE, ItemKind.FOUND, day).orElseThrow();
        assertThat(result.status()).isEqualTo(Status.FAILED);
        assertThat(result.totalCount()).isNull();
        assertThat(countRows(day)).isZero();
        server.verify();
    }

    private DaySyncService runner() {
        SourceFeed<FoundItem> feed = new SourceFeed<>(SOURCE, fetcher::isEnabled, fetcher, foundSink);
        return new DaySyncService(new SourceRegistry(List.of(feed)), syncDays, 0);
    }

    /** 표본 응답을 {@code day}의 것으로 바꾼다. */
    private static String listFor(LocalDate day) throws IOException {
        return fixture("daejeon/lost-list.xml").replace("2026-12-11", day.toString()).replace("2026-12-12", day.toString());
    }

    private void respond(LocalDate day, String body) {
        server.expect(requestTo(containsString("sDate=" + ymd(day))))
            .andRespond(withSuccess(body, MediaType.TEXT_XML));
    }

    private int countRows(LocalDate day) {
        return jdbc.queryForObject("SELECT count(*) FROM found_items WHERE source = ? AND fd_ymd = ?",
            Integer.class, SOURCE, ymd(day));
    }

    private static String ymd(LocalDate day) {
        return day.format(java.time.format.DateTimeFormatter.BASIC_ISO_DATE);
    }
}
