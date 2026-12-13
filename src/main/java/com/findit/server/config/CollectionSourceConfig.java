package com.findit.server.config;

import com.findit.server.application.collection.FoundItemSink;
import com.findit.server.application.collection.LostItemSink;
import com.findit.server.application.collection.SourceFeed;
import com.findit.server.application.collection.SourceRegistry;
import com.findit.server.infrastructure.daejeon.DaejeonMetroFetcher;
import com.findit.server.infrastructure.police.GyeonggiPoliceFetchers;
import com.findit.server.infrastructure.police.PoliceDayFetchers;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 수집 출처 표. 출처를 더하려면 수집기를 하나 구현하고 여기에 한 줄을 더한다.
 * 출처 이름은 found_items.source, lost_items.source, sync_day.source 에 그대로 남는다.
 */
@Configuration
public class CollectionSourceConfig {

    @Bean
    public SourceRegistry sourceRegistry(PoliceDayFetchers police, DaejeonMetroFetcher daejeon, GyeonggiPoliceFetchers policeGg,
                                         FoundItemSink found, LostItemSink lost,
                                         @Value("${police.api.found-items-url}") String policeFoundPath,
                                         @Value("${police.api.lost-items-url}") String policeLostPath,
                                         @Value("${police.api.portal-found-items-url}") String portalFoundPath) {
        return new SourceRegistry(List.of(
            new SourceFeed<>("police", police::isEnabled, police.found(policeFoundPath), found),
            new SourceFeed<>("police", police::isEnabled, police.lost(policeLostPath), lost),
            new SourceFeed<>("police-portal", police::isEnabled, police.found(portalFoundPath), found),
            new SourceFeed<>(DaejeonMetroFetcher.SOURCE, daejeon::isEnabled, daejeon, found),
            new SourceFeed<>(GyeonggiPoliceFetchers.SOURCE, policeGg::isEnabled, policeGg.found(), found),
            new SourceFeed<>(GyeonggiPoliceFetchers.SOURCE, policeGg::isEnabled, policeGg.lost(), lost)
        ));
    }
}
