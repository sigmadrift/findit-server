package com.findit.server.application.collection;

import java.util.List;

/** 수집하는 출처의 표. 표는 {@code config.CollectionSourceConfig}가 만든다. */
public record SourceRegistry(List<SourceFeed<?>> feeds) {
}
