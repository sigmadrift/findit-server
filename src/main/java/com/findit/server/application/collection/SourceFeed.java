package com.findit.server.application.collection;

import java.util.function.BooleanSupplier;

/**
 * 수집 표의 한 줄: 출처 하나가 한 종류의 물품을 어디서 받아 어디에 저장하는지.
 * sync_day 의 (source, kind) 와 1:1 이다.
 */
public record SourceFeed<T>(String source, BooleanSupplier enabled, DayFetcher<T> fetcher, ItemSink<T> sink) {

    public ItemKind kind() {
        return sink.kind();
    }

    public boolean isEnabled() {
        return enabled.getAsBoolean();
    }

    public String label() {
        return source + "/" + kind().code();
    }
}
