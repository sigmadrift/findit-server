package com.findit.server.config;

import com.findit.server.infrastructure.storage.UploadProperties;
import com.findit.server.interceptor.RequestCounterInterceptor;
import java.nio.file.Paths;
import java.util.LinkedHashSet;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Spring MVC 구성 클래스
 * 인터셉터, 정적 리소스(업로드 파일), CORS 등 MVC 관련 설정 구성
 */
@Configuration
@EnableConfigurationProperties(UploadProperties.class)
public class WebMvcConfig implements WebMvcConfigurer {

    private final RequestCounterInterceptor requestCounterInterceptor;
    private final UploadProperties uploadProperties;

    @Value("${app.frontend.base-url:}")
    private String frontendBaseUrl;

    public WebMvcConfig(RequestCounterInterceptor requestCounterInterceptor,
                        UploadProperties uploadProperties) {
        this.requestCounterInterceptor = requestCounterInterceptor;
        this.uploadProperties = uploadProperties;
    }

    /**
     * 인터셉터 등록
     */
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(requestCounterInterceptor)
                .addPathPatterns("/api/**"); // API 경로에만 적용
    }

    /**
     * 업로드된 파일(아바타 등)을 정적 서빙한다.
     * 공개 prefix(app.upload.public-base, 예: /uploads) → 로컬 디렉토리(app.upload.dir).
     */
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        String base = uploadProperties.getPublicBase();
        if (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        String location = Paths.get(uploadProperties.getDir())
                .toAbsolutePath().normalize().toUri().toString();
        registry.addResourceHandler(base + "/**")
                .addResourceLocations(location);
    }

    /**
     * CORS 설정. 와일드카드(*) 대신 설정된 프론트엔드 origin과 로컬 개발 origin만 허용한다.
     */
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        Set<String> origins = new LinkedHashSet<>();
        // app.frontend.base-url 은 콤마로 여러 origin 지정 가능(예: 운영 도메인 + vercel 도메인).
        if (StringUtils.hasText(frontendBaseUrl)) {
            for (String origin : frontendBaseUrl.split(",")) {
                if (StringUtils.hasText(origin)) {
                    origins.add(stripTrailingSlash(origin.trim()));
                }
            }
        }
        origins.add("http://localhost:5173");
        origins.add("http://localhost:5174");

        registry.addMapping("/**")
                .allowedOrigins(origins.toArray(String[]::new))
                .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .allowCredentials(false);
    }

    private String stripTrailingSlash(String value) {
        return value.endsWith("/") ? value.substring(0, value.length() - 1) : value;
    }
}
