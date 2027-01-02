package com.findit.server.config.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * {@code Authorization: Bearer <accessToken>} 헤더가 유효하면 ROLE_USER 인증을 세팅한다(비차단형).
 * 토큰이 없거나 무효해도 차단하지 않고 통과시키며, 실제 접근 제어는 SecurityConfig 의 인가 규칙이 담당한다.
 * principal 은 userId(String) 이므로 컨트롤러에서 {@code @AuthenticationPrincipal String userId} 로 받을 수 있다.
 * SecurityConfig 에서 @Bean 으로 등록한다.
 */
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    /** 인증의 details. 토큰을 발급할 때의 사용자 토큰 버전이다. 지금 버전과 같은지는 확인하지 않은 값이다. */
    record Token(Integer version) {
    }

    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtTokenProvider tokenProvider;

    public JwtAuthenticationFilter(JwtTokenProvider tokenProvider) {
        this.tokenProvider = tokenProvider;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
        FilterChain filterChain) throws ServletException, IOException {

        String header = request.getHeader("Authorization");
        if (StringUtils.hasText(header) && header.startsWith(BEARER_PREFIX)) {
            String token = header.substring(BEARER_PREFIX.length());
            String userId = tokenProvider.validateAccessTokenAndGetUserId(token);
            if (userId != null
                && SecurityContextHolder.getContext().getAuthentication() == null) {
                var authentication = new UsernamePasswordAuthenticationToken(
                    userId, null, List.of(new SimpleGrantedAuthority("ROLE_USER")));
                authentication.setDetails(new Token(tokenProvider.getTokenVersion(token, false)));
                SecurityContextHolder.getContext().setAuthentication(authentication);
            }
        }
        filterChain.doFilter(request, response);
    }
}
