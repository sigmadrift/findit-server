package com.findit.server.config.security;

import jakarta.annotation.PostConstruct;
import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.StringUtils;

@ConfigurationProperties(prefix = "security.api")
public class SecurityProperties {

    private boolean enabled = true;
    private String headerName = "X-API-KEY";
    private String key;
    private final List<String> permitAll = new ArrayList<>(List.of(
        "/api/health/**",
        "/actuator/health",
        "/actuator/health/**",
        "/swagger-ui/**",
        "/v3/api-docs/**",
        // 검색엔진이 받는 페이지
        "/place/*",
        "/category/*",
        "/sitemap.xml"
    ));
    /**
     * API 키 인증을 적용하지 않는 사용자 도메인 경로(JWT 기반). 이 경로들은 API 키 필터를 건너뛰고,
     * 실제 접근 제어는 SecurityConfig 의 인가 규칙(JWT)이 담당한다.
     */
    private final List<String> jwtPaths = new ArrayList<>(List.of(
        "/api/auth/**",
        "/api/profiles/**",
        "/api/community/**",
        "/api/uploads/**",
        "/api/bookmarks/**",
        "/api/notifications/**",
        "/api/admin/**",
        "/uploads/**"
    ));

    @PostConstruct
    void validate() {
        if (enabled && !StringUtils.hasText(key)) {
            throw new IllegalStateException("security.api.key must be provided when API security is enabled");
        }
        if (!StringUtils.hasText(headerName)) {
            headerName = "X-API-KEY";
        }
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getHeaderName() {
        return headerName;
    }

    public void setHeaderName(String headerName) {
        this.headerName = headerName;
    }

    public String getKey() {
        return key;
    }

    public void setKey(String key) {
        this.key = key;
    }

    public List<String> getPermitAll() {
        return permitAll;
    }

    public List<String> getJwtPaths() {
        return jwtPaths;
    }
}
