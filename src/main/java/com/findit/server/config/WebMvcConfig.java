package com.findit.server.config;

import com.findit.server.application.auth.AdminAccess;
import com.findit.server.config.security.ViewerArgumentResolver;
import com.findit.server.infrastructure.storage.UploadProperties;
import com.findit.server.interceptor.RequestCounterInterceptor;
import java.nio.file.Paths;
import java.util.List;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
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

    private final FrontendOrigins frontendOrigins;
    private final ObjectProvider<AdminAccess> adminAccess;

    public WebMvcConfig(RequestCounterInterceptor requestCounterInterceptor,
                        UploadProperties uploadProperties,
                        @Value("${app.frontend.base-url:}") String frontendBaseUrl,
                        ObjectProvider<AdminAccess> adminAccess) {
        this.requestCounterInterceptor = requestCounterInterceptor;
        this.uploadProperties = uploadProperties;
        this.frontendOrigins = new FrontendOrigins(frontendBaseUrl);
        this.adminAccess = adminAccess;
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(new ViewerArgumentResolver(adminAccess));
    }

    @Bean
    public FrontendOrigins frontendOrigins() {
        return frontendOrigins;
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
        // 폴더가 아직 없으면 toUri 가 끝에 / 를 붙이지 않는다. 그대로 두면 첫 업로드로 폴더가 생겨도 파일이 열리지 않는다.
        registry.addResourceHandler(base + "/**")
                .addResourceLocations(location.endsWith("/") ? location : location + "/");
    }

    /**
     * CORS 설정. 와일드카드(*) 대신 설정된 프론트엔드 origin과 로컬 개발 origin만 허용한다.
     */
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/**")
                .allowedOrigins(frontendOrigins.browserOrigins().toArray(String[]::new))
                .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .allowCredentials(false);
    }
}
