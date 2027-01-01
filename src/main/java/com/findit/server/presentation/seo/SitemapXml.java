package com.findit.server.presentation.seo;

import com.findit.server.application.seo.FoundItemListingService.IndexedPage;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.web.util.HtmlUtils;

final class SitemapXml {

    private static final List<String> FIXED_PATHS = List.of("/", "/getlist", "/lostlist");

    private SitemapXml() {
    }

    static String render(String siteUrl, List<IndexedPage> pages) {
        StringBuilder xml = new StringBuilder("""
            <?xml version="1.0" encoding="UTF-8"?>
            <urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">
            """);
        for (String path : FIXED_PATHS) {
            xml.append("<url><loc>").append(escape(siteUrl + path)).append("</loc></url>\n");
        }
        for (IndexedPage page : pages) {
            xml.append("<url><loc>").append(escape(siteUrl + page.path())).append("</loc><lastmod>")
                .append(page.latest()).append("</lastmod></url>\n");
        }
        return xml.append("</urlset>\n").toString();
    }

    private static String escape(String url) {
        return HtmlUtils.htmlEscape(url, StandardCharsets.UTF_8.name());
    }
}
