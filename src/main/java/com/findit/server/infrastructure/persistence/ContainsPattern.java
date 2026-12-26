package com.findit.server.infrastructure.persistence;

import java.util.Locale;

/** 검색어를 search_text 에 거는 LIKE 패턴(ESCAPE '\')으로 바꾼다. 검색어의 %, _, \ 는 글자 그대로 찾는다. */
public final class ContainsPattern {

    private ContainsPattern() {
    }

    public static String of(String keyword) {
        return "%" + escape(keyword.strip().toLowerCase(Locale.ROOT)) + "%";
    }

    /** LIKE 가 %, _, \\ 를 글자 그대로 찾게 한다. */
    public static String escape(String text) {
        return text
            .replace("\\", "\\\\")
            .replace("%", "\\%")
            .replace("_", "\\_");
    }
}
