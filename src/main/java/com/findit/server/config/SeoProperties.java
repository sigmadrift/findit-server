package com.findit.server.config;

import java.net.URI;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 검색엔진용 페이지 설정.
 *
 * @param siteUrl  프론트 출처. 끝에 슬래시가 없다. canonical 과 sitemap 주소의 바탕이다.
 * @param shellUrl 내용을 채워 넣을 프론트 index.html 의 주소.
 */
@ConfigurationProperties(prefix = "seo")
public record SeoProperties(String siteUrl, URI shellUrl) {
}
