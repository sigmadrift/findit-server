package com.findit.server.infrastructure.frontend;

import com.findit.server.config.SeoProperties;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import org.jsoup.Jsoup;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

/**
 * 프론트의 index.html. 프론트를 새로 배포하면 그 안의 자산 파일 이름이 바뀌므로 1분만 들고 있는다.
 * 받지 못하면 마지막으로 받은 것을 계속 쓴다.
 */
@Component
public class AppShell {

    /** 리액트가 화면을 그리는 자리. 이것이 없는 응답은 index.html 이 아니다. */
    public static final String ROOT_ID = "root";

    private static final Logger log = LoggerFactory.getLogger(AppShell.class);
    private static final Duration TTL = Duration.ofMinutes(1);
    /** 프론트가 죽어 있는 동안 요청마다 타임아웃을 기다리지 않게 한다. */
    private static final Duration RETRY_AFTER_FAILURE = Duration.ofSeconds(10);

    private final RestTemplate restTemplate;
    private final URI url;
    private final Clock clock;

    private String lastFetched;
    private Instant nextFetchAt = Instant.MIN;

    public AppShell(RestTemplateBuilder builder, SeoProperties properties, Clock clock) {
        this.restTemplate = builder
            .setConnectTimeout(Duration.ofSeconds(2))
            .setReadTimeout(Duration.ofSeconds(3))
            .build();
        this.url = properties.shellUrl();
        this.clock = clock;
    }

    /** 한 번도 받지 못했으면 빈 값. */
    public synchronized Optional<String> html() {
        Instant now = clock.instant();
        if (!now.isBefore(nextFetchAt)) {
            try {
                lastFetched = fetch();
                nextFetchAt = now.plus(TTL);
            } catch (RuntimeException e) {
                log.warn("[화면 틀] 받지 못해 {}: {}", lastFetched == null ? "페이지를 낼 수 없음" : "이전 것을 씀", e.getMessage());
                nextFetchAt = now.plus(RETRY_AFTER_FAILURE);
            }
        }
        return Optional.ofNullable(lastFetched);
    }

    private String fetch() {
        byte[] body = restTemplate.getForObject(url, byte[].class);
        String html = body == null ? "" : new String(body, StandardCharsets.UTF_8);
        if (Jsoup.parse(html).getElementById(ROOT_ID) == null) {
            throw new IllegalStateException(url + " 의 응답에 #" + ROOT_ID + " 가 없습니다.");
        }
        return html;
    }
}
