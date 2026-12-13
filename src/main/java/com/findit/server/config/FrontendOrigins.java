package com.findit.server.config;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 프론트엔드 출처 목록. app.frontend.base-url 을 쉼표로 나눈 값이고, 첫 출처가 대표 주소다.
 * CORS 와 로그인 콜백 주소는 목록 전체와 로컬 개발 출처를 허용하고, 메일에 넣는 링크는 대표 주소로 만든다.
 */
public class FrontendOrigins {

    private static final List<String> LOCAL_DEV_ORIGINS = List.of("http://localhost:5173", "http://localhost:5174");

    private final List<String> origins;

    public FrontendOrigins(String configured) {
        this.origins = Arrays.stream(configured.split(","))
            .map(String::trim)
            .filter(origin -> !origin.isEmpty())
            .map(origin -> origin.endsWith("/") ? origin.substring(0, origin.length() - 1) : origin)
            .distinct()
            .toList();
    }

    /** 브라우저가 프론트를 여는 출처 전부: 설정된 출처와 로컬 개발 출처. */
    public Set<String> browserOrigins() {
        Set<String> browser = new LinkedHashSet<>(origins);
        browser.addAll(LOCAL_DEV_ORIGINS);
        return browser;
    }

    public String primary() {
        if (origins.isEmpty()) {
            throw new IllegalStateException("app.frontend.base-url 이 비어 있어 프론트엔드 주소를 알 수 없습니다.");
        }
        return origins.get(0);
    }
}
