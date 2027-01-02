package com.findit.server.config.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.findit.server.application.common.ApiResponse;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * 인증과 신고 엔드포인트에 대한 단순 인메모리 IP별 고정 윈도우 레이트 리미터.
 * 외부 의존성 없이 {@link ConcurrentHashMap} 기반으로 동작한다(단일 인스턴스 기준).
 *
 * <ul>
 *   <li>POST /api/auth/login : 10회/분</li>
 *   <li>POST /api/auth/oauth/{provider}/start, /login : 각 10회/분(제공자 합산)</li>
 *   <li>POST /api/auth/request-password-reset : 5회/시간</li>
 *   <li>POST /api/auth/reset-password : 5회/시간</li>
 *   <li>POST /api/community/.../reports : 10회/분(글·댓글 신고 합산)</li>
 * </ul>
 * 초과 시 표준 {@link ApiResponse} 오류 형식으로 429를 반환한다.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class AuthRateLimitFilter extends OncePerRequestFilter {

    private static final long MINUTE_MILLIS = 60_000L;
    private static final long HOUR_MILLIS = 60 * 60_000L;

    private record Limit(String path, int maxRequests, long windowMillis) {}

    private static final Limit[] LIMITS = {
        new Limit("/api/auth/login", 10, MINUTE_MILLIS),
        new Limit("/api/auth/oauth/*/start", 10, MINUTE_MILLIS),
        new Limit("/api/auth/oauth/*/login", 10, MINUTE_MILLIS),
        new Limit("/api/auth/request-password-reset", 5, HOUR_MILLIS),
        new Limit("/api/auth/reset-password", 5, HOUR_MILLIS),
        new Limit("/api/community/**/reports", 10, MINUTE_MILLIS)
    };

    /** key = path|ip, value = 현재 윈도우 카운터 */
    private final Map<String, Window> counters = new ConcurrentHashMap<>();
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final AntPathMatcher pathMatcher = new AntPathMatcher();

    private static final class Window {
        volatile long windowStart;
        final AtomicInteger count = new AtomicInteger(0);

        Window(long windowStart) {
            this.windowStart = windowStart;
        }
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
        FilterChain filterChain) throws ServletException, IOException {

        if ("POST".equalsIgnoreCase(request.getMethod())) {
            Limit limit = matchLimit(request.getRequestURI());
            if (limit != null && isRateLimited(limit, clientIp(request))) {
                writeTooManyRequests(response);
                return;
            }
        }
        filterChain.doFilter(request, response);
    }

    private Limit matchLimit(String uri) {
        if (uri == null) {
            return null;
        }
        for (Limit limit : LIMITS) {
            if (pathMatcher.match(limit.path(), uri)) {
                return limit;
            }
        }
        return null;
    }

    private boolean isRateLimited(Limit limit, String ip) {
        long now = System.currentTimeMillis();
        String key = limit.path() + "|" + ip;
        Window window = counters.computeIfAbsent(key, k -> new Window(now));
        synchronized (window) {
            if (now - window.windowStart >= limit.windowMillis()) {
                window.windowStart = now;
                window.count.set(0);
            }
            return window.count.incrementAndGet() > limit.maxRequests();
        }
    }

    private String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (StringUtils.hasText(forwarded)) {
            int comma = forwarded.indexOf(',');
            return (comma > 0 ? forwarded.substring(0, comma) : forwarded).trim();
        }
        return request.getRemoteAddr();
    }

    private void writeTooManyRequests(HttpServletResponse response) throws IOException {
        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        ApiResponse<Void> body = ApiResponse.error("요청이 너무 많습니다. 잠시 후 다시 시도해 주세요.");
        objectMapper.writeValue(response.getWriter(), body);
    }
}
