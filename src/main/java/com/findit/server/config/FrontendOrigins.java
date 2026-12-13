package com.findit.server.config;

import java.util.Arrays;
import java.util.List;

/**
 * 프론트엔드 출처 목록. app.frontend.base-url 을 쉼표로 나눈 값이고, 첫 출처가 대표 주소다.
 * CORS 는 목록 전체를 허용하고, 메일에 넣는 링크는 대표 주소로 만든다.
 */
public class FrontendOrigins {

    private final List<String> origins;

    public FrontendOrigins(String configured) {
        this.origins = Arrays.stream(configured.split(","))
            .map(String::trim)
            .filter(origin -> !origin.isEmpty())
            .map(origin -> origin.endsWith("/") ? origin.substring(0, origin.length() - 1) : origin)
            .distinct()
            .toList();
    }

    public List<String> all() {
        return origins;
    }

    public String primary() {
        if (origins.isEmpty()) {
            throw new IllegalStateException("app.frontend.base-url 이 비어 있어 프론트엔드 주소를 알 수 없습니다.");
        }
        return origins.get(0);
    }
}
