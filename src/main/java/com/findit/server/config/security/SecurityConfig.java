package com.findit.server.config.security;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * 보안 설정.
 *
 * <p>두 가지 인증이 공존한다:
 * <ul>
 *   <li>분실/습득물 등 데이터 API : 기존 {@code X-API-KEY} (ApiKeyAuthenticationFilter)</li>
 *   <li>사용자 도메인(/api/auth, /api/profiles, /api/community, /api/uploads, /api/admin 등) : JWT
 *       (JwtAuthenticationFilter). 이 경로들은 API 키 필터가 건너뛴다(SecurityProperties.jwtPaths).</li>
 * </ul>
 * CORS preflight(OPTIONS)는 항상 허용하며, 실제 CORS 헤더는 {@code WebMvcConfig} 가 처리한다.
 */
@Configuration
@EnableConfigurationProperties({SecurityProperties.class, JwtProperties.class})
public class SecurityConfig {

    @Bean
    @ConditionalOnProperty(name = "security.api.enabled", havingValue = "true")
    public ApiKeyAuthenticationFilter apiKeyAuthenticationFilter(SecurityProperties securityProperties) {
        return new ApiKeyAuthenticationFilter(securityProperties);
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public JwtTokenProvider jwtTokenProvider(JwtProperties jwtProperties) {
        return new JwtTokenProvider(jwtProperties);
    }

    @Bean
    public JwtAuthenticationFilter jwtAuthenticationFilter(JwtTokenProvider jwtTokenProvider) {
        return new JwtAuthenticationFilter(jwtTokenProvider);
    }

    /** JWT 필터가 서블릿 컨테이너에 자동 등록(이중 실행)되지 않도록 비활성화. Security 체인에서만 사용. */
    @Bean
    public FilterRegistrationBean<JwtAuthenticationFilter> jwtFilterRegistration(
            JwtAuthenticationFilter filter) {
        FilterRegistrationBean<JwtAuthenticationFilter> registration =
            new FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }

    @Bean
    public RestAuthenticationEntryPoint restAuthenticationEntryPoint() {
        return new RestAuthenticationEntryPoint();
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http,
        SecurityProperties securityProperties,
        JwtAuthenticationFilter jwtAuthenticationFilter,
        RestAuthenticationEntryPoint authenticationEntryPoint,
        ObjectProvider<ApiKeyAuthenticationFilter> apiKeyAuthenticationFilterProvider) throws Exception {

        // CORS는 WebMvcConfig 의 전역 매핑이 처리한다. preflight(OPTIONS)는 아래 인가에서 permitAll.
        http
            .csrf(csrf -> csrf.disable())
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .httpBasic(httpBasic -> httpBasic.disable())
            .formLogin(form -> form.disable())
            .exceptionHandling(ex -> ex.authenticationEntryPoint(authenticationEntryPoint));

        if (securityProperties.isEnabled()) {
            http.authorizeHttpRequests(auth -> auth
                // CORS preflight
                .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                // 공개 (health/actuator/swagger/검색엔진용 페이지)
                .requestMatchers(securityProperties.getPermitAll().toArray(String[]::new)).permitAll()
                // 정적 업로드 파일
                .requestMatchers("/uploads/**").permitAll()
                // 공개 인증 엔드포인트
                .requestMatchers(HttpMethod.POST,
                    "/api/auth/signup", "/api/auth/login", "/api/auth/refresh",
                    "/api/auth/request-password-reset", "/api/auth/reset-password",
                    "/api/auth/oauth/*/start", "/api/auth/oauth/*/login").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/auth/oauth/providers").permitAll()
                // 내 글/내 댓글은 인증 필요 (공개 GET 규칙보다 먼저)
                .requestMatchers(HttpMethod.GET, "/api/community/me/**").authenticated()
                // 공개 조회 (프로필/커뮤니티 GET)
                .requestMatchers(HttpMethod.GET, "/api/profiles/**", "/api/community/**").permitAll()
                // 로그인 필요 (JWT)
                .requestMatchers("/api/auth/me", "/api/auth/logout", "/api/auth/password").authenticated()
                .requestMatchers("/api/uploads/**").authenticated()
                .requestMatchers("/api/bookmarks/**").authenticated()
                .requestMatchers("/api/notifications/**").authenticated()
                // 관리자인지는 CommunityReportService 가 Viewer 로 본다(아니면 403)
                .requestMatchers("/api/admin/**").authenticated()
                .requestMatchers(HttpMethod.POST, "/api/community/**").authenticated()
                .requestMatchers(HttpMethod.PUT, "/api/community/**").authenticated()
                .requestMatchers(HttpMethod.DELETE, "/api/community/**").authenticated()
                .requestMatchers(HttpMethod.POST, "/api/profiles/**").authenticated()
                .requestMatchers(HttpMethod.PATCH, "/api/profiles/**").authenticated()
                .requestMatchers(HttpMethod.PUT, "/api/profiles/**").authenticated()
                .requestMatchers(HttpMethod.DELETE, "/api/profiles/**").authenticated()
                // 그 외(데이터 API 등) : API 키 필요(ROLE_API)
                .anyRequest().authenticated());

            apiKeyAuthenticationFilterProvider.ifAvailable(filter ->
                http.addFilterBefore(filter, UsernamePasswordAuthenticationFilter.class));
        } else {
            http.authorizeHttpRequests(auth -> auth.anyRequest().permitAll());
        }

        // JWT 필터는 보안 활성화 여부와 무관하게 항상 동작(현재 사용자 식별용)
        http.addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}
