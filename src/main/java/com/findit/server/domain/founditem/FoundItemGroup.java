package com.findit.server.domain.founditem;

import java.time.LocalDate;

/** 보관 장소나 분류 이름 하나로 묶은 습득물의 건수와 마지막 습득일. */
public record FoundItemGroup(String name, long count, LocalDate latest) {

    public FoundItemGroup(String name, long count, String latestYmd) {
        this(name, count, FoundDate.of(latestYmd).toLocalDate());
    }

    public FoundItemGroup named(String newName) {
        return new FoundItemGroup(newName, count, latest);
    }

    public FoundItemGroup plus(FoundItemGroup other) {
        return new FoundItemGroup(name, count + other.count, latest.isAfter(other.latest) ? latest : other.latest);
    }
}
