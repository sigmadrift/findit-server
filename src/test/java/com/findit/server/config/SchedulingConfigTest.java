package com.findit.server.config;

import com.findit.server.application.collection.DayPage;
import com.findit.server.application.collection.DaySyncService;
import com.findit.server.application.collection.ItemKind;
import com.findit.server.application.collection.ItemSink;
import com.findit.server.application.collection.SourceFeed;
import com.findit.server.application.collection.SourceRegistry;
import com.findit.server.domain.founditem.FoundItem;
import com.findit.server.infrastructure.persistence.collection.SyncDayRepository;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class SchedulingConfigTest {

    private static final ItemSink<FoundItem> EMPTY_SINK = new ItemSink<>() {
        @Override
        public ItemKind kind() {
            return ItemKind.FOUND;
        }

        @Override
        public List<FoundItem> save(String source, List<FoundItem> items) {
            return List.of();
        }
    };

    private final List<LocalDate> fetched = new ArrayList<>();

    @Test
    void 빈_날_채우기는_최근_7일_바로_앞날부터_설정한_일수까지_거슬러_본다() {
        SourceFeed<FoundItem> feed = new SourceFeed<>("window", () -> true, (ymd, page, size) -> {
            fetched.add(ymd);
            return new DayPage<>(List.of(), 0, 0, List.of());
        }, EMPTY_SINK);
        DaySyncService service = new DaySyncService(new SourceRegistry(List.of(feed)), mock(SyncDayRepository.class), 0);
        SchedulingConfig config = new SchedulingConfig(service, null, 10, 30);
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Seoul"));

        config.fillGaps();

        assertThat(fetched).containsExactly(today.minusDays(7), today.minusDays(8), today.minusDays(9), today.minusDays(10));
        fetched.clear();

        config.collectLastWeek();

        assertThat(fetched).as("정기 수집은 그대로 오늘부터 7일").hasSize(7).startsWith(today).endsWith(today.minusDays(6));
    }
}
