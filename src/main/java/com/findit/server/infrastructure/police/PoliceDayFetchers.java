package com.findit.server.infrastructure.police;

import com.findit.server.application.collection.DayFetcher;
import com.findit.server.application.collection.DayPage;
import com.findit.server.domain.founditem.FoundItem;
import com.findit.server.domain.lostitem.LostItem;
import com.findit.server.infrastructure.police.client.PoliceApiClient;
import com.findit.server.infrastructure.police.dto.PoliceApiFoundItemResponse;
import com.findit.server.infrastructure.police.dto.PoliceApiLostItemResponse;
import com.findit.server.infrastructure.police.mapper.FoundItemMapper;
import com.findit.server.infrastructure.police.mapper.LostItemMapper;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * 경찰청 출처의 수집기. 경찰관서 습득물·분실물과 포털기관 습득물은 경로만 다르고
 * 요청 변수와 응답 형태가 같으므로 경로를 받아 수집기를 만든다.
 */
@Component
public class PoliceDayFetchers {

    private static final Logger log = LoggerFactory.getLogger(PoliceDayFetchers.class);

    private final PoliceApiClient client;
    private final FoundItemMapper foundMapper;
    private final LostItemMapper lostMapper;

    public PoliceDayFetchers(PoliceApiClient client, FoundItemMapper foundMapper, LostItemMapper lostMapper) {
        this.client = client;
        this.foundMapper = foundMapper;
        this.lostMapper = lostMapper;
    }

    public boolean isEnabled() {
        return client.isEnabled();
    }

    /** 습득일자 기준 하루치 습득물. 정규화하지 못한 원본은 목록에서 빠진다(받은 건수에는 든다). */
    public DayFetcher<FoundItem> found(String path) {
        return (ymd, page, pageSize) -> {
            PoliceApiFoundItemResponse response =
                client.fetchList(path, ymd, ymd, page, pageSize, PoliceApiFoundItemResponse.class);
            List<FoundItem> items = normalize(response.getItems(), foundMapper::map);
            return new DayPage<>(items, response.getItems().size(), response.getTotalCount(), List.of());
        };
    }

    public DayFetcher<LostItem> lost(String path) {
        return (ymd, page, pageSize) -> {
            PoliceApiLostItemResponse response =
                client.fetchList(path, ymd, ymd, page, pageSize, PoliceApiLostItemResponse.class);
            List<LostItem> items = normalize(response.getItems(), lostMapper::map);
            return new DayPage<>(items, response.getItems().size(), response.getTotalCount(), List.of());
        };
    }

    /** 원본 한 건의 형식 오류가 그날 수집 전체를 실패로 만들지 않도록 건 단위로 거른다. */
    private static <S, T> List<T> normalize(List<S> raw, Function<S, T> mapper) {
        return raw.stream().map(source -> {
            try {
                return mapper.apply(source);
            } catch (RuntimeException e) {
                log.warn("[수집] 정규화하지 못한 원본을 건너뜀: {}", e.getMessage());
                return null;
            }
        }).filter(Objects::nonNull).toList();
    }
}
