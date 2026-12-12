package com.findit.server.application.collection;

import com.findit.server.application.collection.SyncDay.Status;
import com.findit.server.domain.founditem.FoundItem;
import com.findit.server.infrastructure.persistence.collection.SyncDayRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

/** 가짜 수집기 + 실제 저장소(PostgreSQL)로 하루치 수집의 결과를 확인한다. 테스트마다 출처 이름과 ID 접두어가 다르다. */
@SpringBootTest
@ActiveProfiles("test")
class DaySyncServiceTest {

    private static final LocalDate DAY = LocalDate.of(2026, 12, 10);

    @Autowired
    FoundItemSink foundSink;
    @Autowired
    SyncDayRepository syncDays;
    @Autowired
    JdbcTemplate jdbc;

    @Test
    void 하루치_2350건을_24페이지로_모두_받는다() {
        FakeSource fake = new FakeSource("T1-", 2350);

        runner(feed("test-full", fake)).sync(List.of(DAY));

        assertThat(countRows("T1-%")).isEqualTo(2350);
        assertThat(fake.calls).isEqualTo(24);
        SyncDay day = syncDays.find("test-full", ItemKind.FOUND, DAY).orElseThrow();
        assertThat(day.status()).isEqualTo(Status.DONE);
        assertThat(day.fetched()).isEqualTo(2350);
        assertThat(day.totalCount()).isEqualTo(2350);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM found_items WHERE atc_id LIKE 'T1-%' AND source = 'test-full'",
            Integer.class)).isEqualTo(2350);
    }

    @Test
    void 일곱째_페이지에서_실패하면_failed로_남고_재실행이_마저_받는다() {
        FakeSource fake = new FakeSource("T2-", 2350);
        fake.failOnPage = 7;
        DaySyncService runner = runner(feed("test-retry", fake));

        runner.sync(List.of(DAY));

        SyncDay failed = syncDays.find("test-retry", ItemKind.FOUND, DAY).orElseThrow();
        assertThat(failed.status()).isEqualTo(Status.FAILED);
        assertThat(failed.fetched()).isEqualTo(600);
        assertThat(countRows("T2-%")).isEqualTo(600);
        assertThat(fake.calls).isEqualTo(6 + DaySyncService.MAX_ATTEMPTS);

        fake.failOnPage = -1;
        runner.sync(List.of(DAY));

        SyncDay done = syncDays.find("test-retry", ItemKind.FOUND, DAY).orElseThrow();
        assertThat(done.status()).isEqualTo(Status.DONE);
        assertThat(done.fetched()).isEqualTo(2350);
        assertThat(countRows("T2-%")).isEqualTo(2350);
    }

    @Test
    void 페이지가_없는_출처가_첫_호출에_전부를_주면_한_번만_부른다() {
        FakeSource whole = new FakeSource("T7-", 150);
        DayFetcher<FoundItem> pageless = (ymd, page, size) -> whole.fetchDay(ymd, 1, 1000);

        runner(feed("test-pageless", pageless)).sync(List.of(DAY));

        assertThat(whole.calls).isEqualTo(1);
        assertThat(countRows("T7-%")).isEqualTo(150);
        assertThat(syncDays.find("test-pageless", ItemKind.FOUND, DAY).orElseThrow().status()).isEqualTo(Status.DONE);
    }

    @Test
    void 같은_날을_두_번_받아도_first_seen_at이_그대로다() throws InterruptedException {
        FakeSource fake = new FakeSource("T3-", 150);
        DaySyncService runner = runner(feed("test-twice", fake));
        runner.sync(List.of(DAY));
        Map<String, Object> before = firstSeen("T3-%");

        Thread.sleep(50);
        fake.namePrefix = "바뀐 이름 ";
        runner.sync(List.of(DAY));

        assertThat(firstSeen("T3-%")).isEqualTo(before).hasSize(150);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM found_items WHERE atc_id LIKE 'T3-%' AND fd_prdt_nm LIKE '바뀐 이름 %'",
            Integer.class)).isEqualTo(150);
    }

    @Test
    void 한_출처가_계속_실패해도_다른_출처는_done이다() {
        int[] brokenCalls = {0};
        DayFetcher<FoundItem> broken = (ymd, page, size) -> {
            brokenCalls[0]++;
            throw new ItemSourceRejectedException("거부됨: SERVICE_KEY_IS_NOT_REGISTERED_ERROR");
        };
        FakeSource ok = new FakeSource("T4-", 250);
        List<LocalDate> days = List.of(DAY, DAY.minusDays(1));

        runner(feed("test-broken", broken), feed("test-ok", ok)).sync(days);

        for (LocalDate day : days) {
            SyncDay brokenDay = syncDays.find("test-broken", ItemKind.FOUND, day).orElseThrow();
            assertThat(brokenDay.status()).isEqualTo(Status.FAILED);
            assertThat(brokenDay.totalCount()).isNull();
            assertThat(syncDays.find("test-ok", ItemKind.FOUND, day).orElseThrow().status()).isEqualTo(Status.DONE);
        }
        assertThat(brokenCalls[0]).as("거부는 재시도하지 않는다").isEqualTo(2);
        assertThat(countRows("T4-%")).isEqualTo(500);
    }

    @Test
    void 다른_출처가_먼저_저장한_atc_id는_그대로_둔다() {
        FakeSource first = new FakeSource("T5-", 10);
        FakeSource second = new FakeSource("T5-", 10);
        second.namePrefix = "나중 출처 ";

        runner(feed("test-first", first), feed("test-second", second)).sync(List.of(DAY));

        assertThat(jdbc.queryForList("SELECT DISTINCT source FROM found_items WHERE atc_id LIKE 'T5-%'", String.class))
            .containsExactly("test-first");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM found_items WHERE atc_id LIKE 'T5-%' AND fd_prdt_nm LIKE '나중 출처 %'",
            Integer.class)).isZero();
        assertThat(syncDays.find("test-second", ItemKind.FOUND, DAY).orElseThrow().status()).isEqualTo(Status.DONE);
    }

    @Test
    void 첫_수집의_물품은_알림_대상이_아니고_그_뒤의_새_물품만_대상이다() {
        FakeSource fake = new FakeSource("T6-", 120);
        List<FoundItem> alerted = new java.util.ArrayList<>();
        ItemSink<FoundItem> sink = new ItemSink<>() {
            @Override
            public ItemKind kind() {
                return ItemKind.FOUND;
            }

            @Override
            public List<FoundItem> save(String source, List<FoundItem> items) {
                return foundSink.save(source, items);
            }

            @Override
            public void afterDay(List<FoundItem> newItems) {
                alerted.addAll(newItems);
            }
        };
        DaySyncService runner = runner(new SourceFeed<>("test-backfill", () -> true, fake, sink));

        runner.sync(List.of(DAY, DAY.minusDays(1)));

        assertThat(countRows("T6-%")).isEqualTo(240);
        assertThat(alerted).as("첫 수집").isEmpty();

        runner.sync(List.of(DAY.plusDays(1)));

        assertThat(alerted).as("그 뒤 수집").hasSize(120);
    }

    private DaySyncService runner(SourceFeed<?>... feeds) {
        return new DaySyncService(new SourceRegistry(List.of(feeds)), syncDays, 0);
    }

    private SourceFeed<FoundItem> feed(String source, DayFetcher<FoundItem> fetcher) {
        return new SourceFeed<>(source, () -> true, fetcher, foundSink);
    }

    private int countRows(String atcIdPattern) {
        return jdbc.queryForObject("SELECT count(*) FROM found_items WHERE atc_id LIKE ?", Integer.class, atcIdPattern);
    }

    private Map<String, Object> firstSeen(String atcIdPattern) {
        return jdbc.queryForList("SELECT atc_id, first_seen_at FROM found_items WHERE atc_id LIKE ?", atcIdPattern)
            .stream().collect(Collectors.toMap(row -> (String) row.get("atc_id"), row -> row.get("first_seen_at")));
    }

    /** {@code total}건을 페이지로 나눠 주는 가짜 출처. ID 는 접두어 + 날짜 + 순번이다. */
    private static final class FakeSource implements DayFetcher<FoundItem> {
        private final String idPrefix;
        private final int total;
        private String namePrefix = "물품 ";
        private int failOnPage = -1;
        private int calls;

        private FakeSource(String idPrefix, int total) {
            this.idPrefix = idPrefix;
            this.total = total;
        }

        @Override
        public DayPage<FoundItem> fetchDay(LocalDate ymd, int page, int pageSize) {
            calls++;
            if (page == failOnPage) {
                throw new IllegalStateException("일시 장애");
            }
            List<FoundItem> items = IntStream.range((page - 1) * pageSize, Math.min(page * pageSize, total))
                .mapToObj(i -> FoundItem.builder()
                    .atcId(idPrefix + ymd + "-" + i)
                    .fdPrdtNm(namePrefix + i)
                    .prdtClNm("지갑")
                    .fdYmd(ymd.toString())
                    .depPlace("보관소")
                    .build())
                .toList();
            return new DayPage<>(items, items.size(), total, List.of());
        }
    }
}
