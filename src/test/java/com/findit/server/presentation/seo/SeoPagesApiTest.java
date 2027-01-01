package com.findit.server.presentation.seo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.findit.server.application.seo.FoundItemListingService;
import com.findit.server.config.SeoProperties;
import com.findit.server.domain.founditem.FoundItem;
import com.findit.server.domain.founditem.FoundItemRepository;
import com.findit.server.infrastructure.frontend.AppShell;
import com.findit.server.infrastructure.police.client.PoliceApiClient;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.stream.IntStream;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.parser.Parser;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;

/**
 * 검색엔진이 받는 HTML 과 sitemap 을 그대로 확인한다. 운영처럼 API 키 검사를 켜고, 화면 틀은 로컬 HTTP 서버가 준다.
 * 행은 수집과 같은 upsert 경로로 넣는다.
 */
@SpringBootTest(properties = "security.api.enabled=true")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class SeoPagesApiTest {

    private static final String SITE = "https://findit.test";

    private static final String SHELL = """
        <!doctype html>
        <html lang="ko">
          <head>
            <meta charset="UTF-8" />
            <title>찾아줘!</title>
            <meta name="description" content="틀의 설명" data-rh="true" />
            <meta property="og:title" content="틀의 제목" data-rh="true" />
            <meta property="og:description" content="틀의 설명" data-rh="true" />
            <script type="module" crossorigin src="/assets/index-new.js"></script>
          </head>
          <body>
            <div id="root"></div>
          </body>
        </html>
        """;

    /** description 과 og 태그가 없던 때의 틀. */
    private static final String OLD_SHELL = """
        <!doctype html>
        <html lang="ko">
          <head>
            <meta charset="UTF-8" />
            <title>찾아줘!</title>
            <script type="module" crossorigin src="/assets/index-old.js"></script>
          </head>
          <body>
            <div id="root"></div>

          </body>
        </html>
        """;

    private static final HttpServer FRONTEND = startFrontend();
    private static volatile int shellStatus;
    private static volatile String shellBody;

    @TestConfiguration
    static class ClockOverride {
        @Bean
        @Primary
        TestClock testClock() {
            return new TestClock();
        }
    }

    static class TestClock extends Clock {
        private Instant now = Instant.parse("2026-12-20T00:00:00Z");

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public Instant instant() {
            return now;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }
    }

    @MockBean
    PoliceApiClient policeApiClient;

    @Autowired
    MockMvc mvc;

    @Autowired
    TestClock clock;

    @Autowired
    FoundItemRepository foundItems;

    @Autowired
    FoundItemListingService listings;

    @Autowired
    JdbcTemplate jdbc;

    @DynamicPropertySource
    static void shellUrl(DynamicPropertyRegistry registry) {
        registry.add("seo.shell-url", SeoPagesApiTest::frontendUrl);
    }

    @AfterAll
    static void stopFrontend() {
        FRONTEND.stop(0);
    }

    /** 앞 테스트가 남긴 틀과 집계를 만료시킨다. */
    @BeforeEach
    void expireCaches() {
        clock.advance(Duration.ofDays(1));
        frontendServes(200, SHELL);
    }

    @Test
    void 장소_페이지는_API_키_없이_틀에_최근_습득물을_채운_HTML_이다() throws Exception {
        save(35, "시험역(시험공사)", "지갑 > 남성용 지갑");
        jdbc.update("UPDATE found_items SET tel = '02-000-0000' WHERE dep_place = '시험역(시험공사)'");

        String html = mvc.perform(get(URI.create("/place/" + "%EC%8B%9C%ED%97%98%EC%97%AD(%EC%8B%9C%ED%97%98%EA%B3%B5%EC%82%AC)")))
            .andExpect(status().isOk())
            .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML))
            .andExpect(header().doesNotExist("X-Robots-Tag"))
            .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        Document page = Jsoup.parse(html);

        assertThat(html).startsWith("<!doctype html>");
        assertThat(page.title()).isEqualTo("시험역(시험공사) 습득물 35건 | 찾아줘!");
        assertThat(onlyOne(page, "meta[name=description]").attr("content")).contains("시험역(시험공사)", "35건", "2026-12-04");
        assertThat(onlyOne(page, "meta[property=og:title]").attr("content")).isEqualTo(page.title());
        assertThat(onlyOne(page, "meta[property=og:description]").attr("content")).contains("시험역(시험공사)");
        String canonical = SITE + "/place/%EC%8B%9C%ED%97%98%EC%97%AD(%EC%8B%9C%ED%97%98%EA%B3%B5%EC%82%AC)";
        assertThat(onlyOne(page, "link[rel=canonical]").attr("href")).isEqualTo(canonical);
        assertThat(onlyOne(page, "meta[property=og:url]").attr("content")).isEqualTo(canonical);
        assertThat(onlyOne(page, "script").attr("src")).isEqualTo("/assets/index-new.js");

        Element root = onlyOne(page, "#root");
        assertThat(onlyOne(page, "#root h1").text()).isEqualTo("시험역(시험공사) 습득물");
        assertThat(root.text()).contains("전체 35건");
        List<String> itemLinks = root.select("a[href^=/getlist/detail/]").eachAttr("href");
        assertThat(itemLinks).hasSize(30).startsWith(
            "/getlist/detail/" + atcId("시험역(시험공사)", 34), "/getlist/detail/" + atcId("시험역(시험공사)", 33));
        assertThat(root.selectFirst("li").text()).isEqualTo("물건34 지갑 > 남성용 지갑 2026-12-04");
        assertThat(html).doesNotContain("내용 글", "02-000-0000");
    }

    @Test
    void 메타_태그가_없는_옛_틀에도_넣어_준다() throws Exception {
        frontendServes(200, OLD_SHELL);
        save(20, "시험역", "지갑 > 기타");

        Document page = open("/place/시험역");

        assertThat(page.title()).isEqualTo("시험역 습득물 20건 | 찾아줘!");
        for (String meta : List.of("meta[name=description]", "meta[property=og:title]", "meta[property=og:description]")) {
            assertThat(onlyOne(page, "head > " + meta + ":not([data-rh])").attr("content")).as(meta).contains("시험역");
        }
        assertThat(onlyOne(page, "head > link[rel=canonical]").attr("href")).startsWith(SITE + "/place/");
        assertThat(onlyOne(page, "#root h1").text()).isEqualTo("시험역 습득물");
        assertThat(onlyOne(page, "script").attr("src")).isEqualTo("/assets/index-old.js");
    }

    @Test
    void 자료에서_온_글자는_태그나_속성이_되지_않는다() throws Exception {
        String place = "<b>\"시험'&역";
        String name = "</a><script>alert(1)</script> \"지갑\" &lt;갈색&gt;";
        foundItems.upsertBatch("police-portal", List.of(FoundItem.builder()
            .atcId("F\"><i>1").fdYmd("20261201").fdPrdtNm(name).prdtClNm("지갑 > <u>기타</u>").depPlace(place).build()));

        Document page = open("/place/" + place);

        assertThat(page.title()).startsWith(place + " 습득물");
        assertThat(onlyOne(page, "meta[property=og:title]").attr("content")).startsWith(place + " 습득물");
        assertThat(onlyOne(page, "#root h1").text()).isEqualTo(place + " 습득물");
        assertThat(onlyOne(page, "#root a[href^=/getlist/detail/]").text()).isEqualTo(name);
        assertThat(page.select("#root script, #root b, #root i, #root u")).isEmpty();
        assertThat(page.select("script")).hasSize(1);
    }

    @Test
    void 대분류_페이지는_세부_분류를_모두_담고_세부_분류_페이지는_그것만_담는다() throws Exception {
        save(20, "시험역", "시험분류 > 하나");
        save(25, "시험서", "시험분류 > 둘");
        save(3, "시험소", "시험분류집 > 하나");

        Document major = open("/category/시험분류");
        Document sub = open("/category/시험분류 > 하나");

        assertThat(onlyOne(major, "h1").text()).isEqualTo("시험분류 습득물");
        assertThat(major.selectFirst("#root").text()).contains("전체 45건");
        assertThat(links(major)).contains("/category/" + encode("시험분류 > 하나"), "/category/" + encode("시험분류 > 둘"));
        assertThat(major.selectFirst("#root li").text()).isEqualTo("물건24 시험분류 > 둘 시험서 2026-11-24");

        assertThat(onlyOne(sub, "h1").text()).isEqualTo("시험분류 > 하나 습득물");
        assertThat(sub.selectFirst("#root").text()).contains("전체 20건").doesNotContain("시험서");
        assertThat(onlyOne(sub, "link[rel=canonical]").attr("href"))
            .isEqualTo(SITE + "/category/%EC%8B%9C%ED%97%98%EB%B6%84%EB%A5%98%20%3E%20%ED%95%98%EB%82%98");
        assertThat(links(sub)).contains("/category/" + encode("시험분류"), "/category/" + encode("시험분류 > 둘"))
            .doesNotContain("/category/" + encode("시험분류집"));
    }

    @Test
    void 장소_페이지는_이름이_비슷한_색인_대상_장소로_이어진다() throws Exception {
        save(20, "시험가역", "지갑 > 기타");
        save(1, "시험나역", "지갑 > 기타");
        save(20, "시험다역", "지갑 > 기타");
        save(19, "시험라역", "지갑 > 기타");
        save(20, "시험마역", "지갑 > 기타");

        assertThat(links(open("/place/시험나역")))
            .contains("/place/" + encode("시험가역"), "/place/" + encode("시험다역"), "/place/" + encode("시험마역"))
            .doesNotContain("/place/" + encode("시험나역"), "/place/" + encode("시험라역"));
    }

    @Test
    void 습득물이_스무_건보다_적으면_내용은_주되_색인을_막고_하나도_없으면_404다() throws Exception {
        save(19, "시험작은역", "시험작은분류 > 하나");

        for (String path : List.of("/place/시험작은역", "/category/시험작은분류")) {
            mvc.perform(get(path)).andExpect(status().isOk()).andExpect(header().string("X-Robots-Tag", "noindex"));
            assertThat(links(open(path))).as(path).contains("/getlist/detail/" + encode(atcId("시험작은역", 18)));
        }
        for (String path : List.of("/place/없는역", "/category/없는분류", "/category/시험작은분류 > 없음")) {
            String html = mvc.perform(get(path)).andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
            assertThat(onlyOne(Jsoup.parse(html), "#root h1").text()).as(path).isEqualTo("습득물이 없습니다");
        }
    }

    @Test
    void 이름이_적히는_카드와_증명서는_어느_페이지에도_싣지_않는다() throws Exception {
        save(25, "시험역(시험공사)", "지갑 > 남성용 지갑");
        save(25, "시험카드역", "카드 > 신용(체크)카드");
        foundItems.upsertBatch("police-portal", List.of(FoundItem.builder()
            .atcId("S-NAMED-1").fdYmd("2026-12-30").fdPrdtNm("시험이름 학생증").prdtClNm("증명서 > 학생증")
            .depPlace("시험역(시험공사)").build()));

        Document place = open("/place/시험역(시험공사)");
        assertThat(place.select("#root").text()).doesNotContain("시험이름");
        assertThat(links(place)).doesNotContain("/getlist/detail/S-NAMED-1", "/category/" + encode("카드"))
            .contains("/getlist/detail/" + encode(atcId("시험역(시험공사)", 24)));

        for (String path : List.of("/category/카드", "/category/카드 > 신용(체크)카드", "/category/증명서", "/place/시험카드역")) {
            mvc.perform(get(path)).andExpect(status().isNotFound());
        }
        assertThat(sitemap().select("urlset > url > loc").eachText())
            .noneMatch(url -> url.contains(encode("카드")) || url.contains(encode("증명서")));
    }

    @Test
    void sitemap_은_색인_대상만_마지막_습득일과_함께_싣고_실린_주소는_모두_열린다() throws Exception {
        save(20, "시험역(시험공사)", "시험분류 > 하나");
        save(19, "시험작은역", "시험작은분류 > 하나");
        for (String rejected : List.of("시험/역", "시험%역", "시험;역", "시험\\역")) {
            save(20, rejected, "시험분류 > 둘");
        }

        Document sitemap = sitemap();
        List<String> locations = sitemap.select("urlset > url > loc").eachText();

        assertThat(locations).startsWith(SITE + "/", SITE + "/getlist", SITE + "/lostlist").doesNotHaveDuplicates();
        assertThat(locations).contains(
            SITE + "/place/%EC%8B%9C%ED%97%98%EC%97%AD(%EC%8B%9C%ED%97%98%EA%B3%B5%EC%82%AC)",
            SITE + "/category/%EC%8B%9C%ED%97%98%EB%B6%84%EB%A5%98",
            SITE + "/category/%EC%8B%9C%ED%97%98%EB%B6%84%EB%A5%98%20%3E%20%ED%95%98%EB%82%98");
        assertThat(locations).noneMatch(url -> url.contains(encode("시험작은")));
        assertThat(locations).noneMatch(url -> url.matches(".*(%2F|%25|%3B|%5C).*"));
        assertThat(sitemap.select("url").stream()
            .filter(url -> url.selectFirst("loc").text().equals(SITE + "/place/" + encode("시험역(시험공사)")))
            .map(url -> url.selectFirst("lastmod").text())).containsExactly("2026-11-19");

        for (String url : locations.subList(3, locations.size())) {
            mvc.perform(get(URI.create(url.substring(SITE.length())))).andExpect(status().isOk())
                .andExpect(header().doesNotExist("X-Robots-Tag"));
        }
    }

    @Test
    void sitemap_은_한_시간이_지나야_새_장소를_싣는다() throws Exception {
        sitemap();
        save(20, "시험새역", "지갑 > 기타");
        String added = SITE + "/place/" + encode("시험새역");

        clock.advance(Duration.ofMinutes(59));
        assertThat(sitemap().select("loc").eachText()).doesNotContain(added);

        clock.advance(Duration.ofMinutes(1));
        assertThat(sitemap().select("loc").eachText()).contains(added);
    }

    @Test
    void 틀은_일_분마다_새로_받고_받지_못하면_마지막_것을_쓴다() throws Exception {
        save(20, "시험역", "지갑 > 기타");
        frontendServes(200, OLD_SHELL);
        assertThat(scriptOf(open("/place/시험역"))).isEqualTo("/assets/index-old.js");

        frontendServes(200, SHELL);
        assertThat(scriptOf(open("/place/시험역"))).isEqualTo("/assets/index-old.js");
        clock.advance(Duration.ofMinutes(1));
        assertThat(scriptOf(open("/place/시험역"))).isEqualTo("/assets/index-new.js");

        clock.advance(Duration.ofMinutes(1));
        frontendServes(502, "");
        assertThat(scriptOf(open("/place/시험역"))).isEqualTo("/assets/index-new.js");

        clock.advance(Duration.ofMinutes(1));
        frontendServes(200, "<html><body>점검 중</body></html>");
        assertThat(scriptOf(open("/place/시험역"))).isEqualTo("/assets/index-new.js");
    }

    @Test
    void 틀을_한_번도_받지_못했으면_503이고_프론트가_살아나면_곧_열린다() throws Exception {
        save(20, "시험역", "지갑 > 기타");
        SeoProperties properties = new SeoProperties(SITE, URI.create(frontendUrl()));
        MockMvc freshlyStarted = MockMvcBuilders.standaloneSetup(new SeoController(
            listings, new AppShell(new RestTemplateBuilder(), properties, clock), properties)).build();

        frontendServes(502, "");
        freshlyStarted.perform(get("/place/시험역")).andExpect(status().isServiceUnavailable())
            .andExpect(header().exists("Retry-After"));
        freshlyStarted.perform(get("/place/없는역")).andExpect(status().isServiceUnavailable());

        frontendServes(200, SHELL);
        clock.advance(Duration.ofSeconds(10));
        freshlyStarted.perform(get("/place/시험역")).andExpect(status().isOk());
    }

    @Test
    void 데이터_API_는_그대로_API_키를_요구한다() throws Exception {
        mvc.perform(get("/api/found-items").param("place", "시험역")).andExpect(status().isUnauthorized());
        mvc.perform(get("/place/시험역/other")).andExpect(status().isUnauthorized());
    }

    /** 2026-10-31 부터 하루에 하나씩 {@code count}건. 이름은 물건0 부터다. */
    private void save(int count, String place, String category) {
        foundItems.upsertBatch("police-portal", IntStream.range(0, count).mapToObj(i -> FoundItem.builder()
            .atcId(atcId(place, i)).fdYmd(LocalDate.of(2026, 10, 31).plusDays(i).toString())
            .fdPrdtNm("물건" + i).prdtClNm(category).depPlace(place).fdSbjt("내용 글").build()).toList());
    }

    private static String atcId(String place, int i) {
        return "S%08X-%03d".formatted(place.hashCode(), i);
    }

    private Document open(String path) throws Exception {
        return Jsoup.parse(mvc.perform(get(path)).andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private Document sitemap() throws Exception {
        return Jsoup.parse(mvc.perform(get("/sitemap.xml")).andExpect(status().isOk())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_XML))
            .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8), "", Parser.xmlParser());
    }

    private static Element onlyOne(Document page, String selector) {
        assertThat(page.select(selector)).as(selector).hasSize(1);
        return page.selectFirst(selector);
    }

    private static List<String> links(Document page) {
        return page.select("#root a").eachAttr("href");
    }

    private static String scriptOf(Document page) {
        return onlyOne(page, "script").attr("src");
    }

    private static String encode(String value) {
        return java.net.URLEncoder.encode(value, StandardCharsets.UTF_8)
            .replace("+", "%20").replace("%28", "(").replace("%29", ")");
    }

    private static void frontendServes(int status, String body) {
        shellStatus = status;
        shellBody = body;
    }

    private static String frontendUrl() {
        return "http://localhost:" + FRONTEND.getAddress().getPort() + "/index.html";
    }

    /** 실제 프론트처럼 charset 없이 와도 UTF-8 로 읽어야 하므로 Content-Type 에 charset 을 넣지 않는다. */
    private static HttpServer startFrontend() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            server.createContext("/index.html", exchange -> {
                byte[] body = shellBody.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "text/html");
                exchange.sendResponseHeaders(shellStatus, body.length == 0 ? -1 : body.length);
                exchange.getResponseBody().write(body);
                exchange.close();
            });
            server.start();
            return server;
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }
}
