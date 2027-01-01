package com.findit.server.presentation.seo;

import com.findit.server.application.seo.FoundItemListing;
import com.findit.server.application.seo.FoundItemListingService;
import com.findit.server.config.SeoProperties;
import com.findit.server.infrastructure.frontend.AppShell;
import io.swagger.v3.oas.annotations.Hidden;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/**
 * 검색엔진이 받는 페이지. 프론트 도메인의 같은 경로를 Caddy 가 이리로 넘긴다.
 * 사람이 열어도 같은 HTML 이 가고, 리액트가 뜨면서 화면을 이어받는다.
 */
@Hidden
@RestController
@RequiredArgsConstructor
@EnableConfigurationProperties(SeoProperties.class)
public class SeoController {

    private static final MediaType HTML = new MediaType(MediaType.TEXT_HTML, StandardCharsets.UTF_8);
    private static final MediaType XML = new MediaType(MediaType.APPLICATION_XML, StandardCharsets.UTF_8);

    private final FoundItemListingService listings;
    private final AppShell shell;
    private final SeoProperties properties;

    @GetMapping("/place/{name}")
    public ResponseEntity<String> place(@PathVariable String name) {
        return page(listings.place(name));
    }

    @GetMapping("/category/{name}")
    public ResponseEntity<String> category(@PathVariable String name) {
        return page(listings.category(name));
    }

    @GetMapping("/sitemap.xml")
    public ResponseEntity<String> sitemap() {
        return ResponseEntity.ok().contentType(XML)
            .body(SitemapXml.render(properties.siteUrl(), listings.indexedPages()));
    }

    private ResponseEntity<String> page(Optional<FoundItemListing> found) {
        Optional<String> shellHtml = shell.html();
        if (shellHtml.isEmpty()) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).contentType(HTML)
                .header(HttpHeaders.RETRY_AFTER, "60")
                .body("잠시 후 다시 시도해 주세요.");
        }
        if (found.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).contentType(HTML)
                .body(ListingHtml.renderNotFound(shellHtml.get()));
        }
        FoundItemListing listing = found.get();
        ResponseEntity.BodyBuilder ok = ResponseEntity.ok().contentType(HTML);
        if (!listing.indexed()) {
            ok.header("X-Robots-Tag", "noindex");
        }
        return ok.body(ListingHtml.render(shellHtml.get(), properties.siteUrl(), listing));
    }
}
