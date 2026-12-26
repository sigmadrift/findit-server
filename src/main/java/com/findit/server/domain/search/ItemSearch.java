package com.findit.server.domain.search;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * 물품 검색 조건. 낱말 묶음은 모두 맞아야 하고(AND), 한 묶음 안에서는 하나만 맞으면 된다(OR).
 * "검정 지갑" 은 [[검정, 블랙, ...], [지갑]] 이다. 날짜는 저장 형식(yyyyMMdd)이고 없으면 null 이다.
 */
public record ItemSearch(List<List<String>> termGroups, String category, String fromYmd, String toYmd) {

    /** 낱말이 이보다 많으면 앞의 것만 쓴다. 낱말마다 본문 전체를 한 번씩 훑는다. */
    public static final int MAX_TERMS = 6;

    private static final DateTimeFormatter YMD = DateTimeFormatter.BASIC_ISO_DATE;

    public static ItemSearch of(String keyword, String category, LocalDate from, LocalDate to) {
        List<List<String>> groups = Arrays.stream(keyword.strip().toLowerCase(Locale.ROOT).split("\\s+"))
            .filter(word -> !word.isEmpty())
            .distinct()
            .limit(MAX_TERMS)
            .map(Synonyms::of)
            .toList();
        return new ItemSearch(groups,
            category == null || category.isBlank() ? null : category.strip(),
            from == null ? null : from.format(YMD),
            to == null ? null : to.format(YMD));
    }
}
