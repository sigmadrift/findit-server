package com.findit.server.presentation.seo;

import com.findit.server.application.seo.FoundItemListing;
import com.findit.server.infrastructure.frontend.AppShell;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

/**
 * 프론트의 index.html 에 습득물 목록을 채운다. 글자는 모두 jsoup 의 text·attr 로 넣어 이스케이프한다.
 * #root 안에 넣은 내용은 리액트가 뜨면서 자기 화면으로 바꾼다.
 */
final class ListingHtml {

    private static final String SITE_NAME = "찾아줘!";

    private ListingHtml() {
    }

    static String render(String shell, String siteUrl, FoundItemListing listing) {
        Document page = parse(shell);
        String heading = listing.name() + " 습득물";
        String count = "%,d건".formatted(listing.count());
        String title = heading + " " + count + " | " + SITE_NAME;
        String description = "%s %s. 마지막 습득일은 %s입니다. 물품명, 분류, 습득일을 보고 잃어버린 물건을 찾아보세요."
            .formatted(heading, count, listing.latest());
        String url = siteUrl + listing.path();

        page.title(title);
        ownedMeta(page, "name", "description", description);
        ownedMeta(page, "property", "og:title", title);
        ownedMeta(page, "property", "og:description", description);
        meta(page, "property", "og:url").attr("content", url);
        headElement(page, "link", "rel", "canonical").attr("href", url);

        Element main = emptyRoot(page).appendElement("main");
        main.appendElement("h1").text(heading);
        main.appendElement("p").text("전체 " + count + ", 마지막 습득일 " + listing.latest());
        main.appendElement("h2").text("최근 습득물");
        Element items = main.appendElement("ul");
        for (FoundItemListing.Item item : listing.newest()) {
            Element row = items.appendElement("li");
            row.appendElement("a").attr("href", item.path()).text(item.name());
            row.appendText(" " + item.category() + " ");
            if (!item.place().equals(listing.name())) {
                row.appendText(item.place() + " ");
            }
            row.appendElement("time").attr("datetime", item.foundDate().toString()).text(item.foundDate().toString());
        }
        Element nav = main.appendElement("nav");
        for (FoundItemListing.Links related : listing.related()) {
            if (related.links().isEmpty()) {
                continue;
            }
            nav.appendElement("h2").text(related.title());
            Element links = nav.appendElement("ul");
            related.links().forEach(link ->
                links.appendElement("li").appendElement("a").attr("href", link.path()).text(link.label()));
        }
        allItemsLink(nav);
        return page.outerHtml();
    }

    static String renderNotFound(String shell) {
        Document page = parse(shell);
        Element main = emptyRoot(page).appendElement("main");
        main.appendElement("h1").text("습득물이 없습니다");
        allItemsLink(main);
        return page.outerHtml();
    }

    private static Document parse(String shell) {
        Document page = Jsoup.parse(shell);
        page.outputSettings().prettyPrint(false);
        return page;
    }

    private static Element emptyRoot(Document page) {
        return page.getElementById(AppShell.ROOT_ID).empty();
    }

    private static void allItemsLink(Element parent) {
        parent.appendElement("p").appendElement("a").attr("href", "/getlist").text("전체 습득물 보기");
    }

    /**
     * 틀에서 data-rh 를 뗀다. 붙어 있으면 프론트의 react-helmet 이 뜨면서 자기가 그리지 않는 태그로 보고 지워,
     * 스크립트를 돌리는 검색엔진이 설명 없는 화면을 보게 된다. 다른 화면으로 옮길 때는 프론트가 이 태그를 지운다.
     */
    private static void ownedMeta(Document page, String key, String name, String content) {
        meta(page, key, name).attr("content", content).removeAttr("data-rh");
    }

    private static Element meta(Document page, String key, String name) {
        return headElement(page, "meta", key, name);
    }

    /** 틀에 이미 있으면 그것을, 없으면 head 끝에 새로 만들어 돌려준다. */
    private static Element headElement(Document page, String tag, String key, String value) {
        Element existing = page.head().selectFirst(tag + "[" + key + "=\"" + value + "\"]");
        return existing != null ? existing : page.head().appendElement(tag).attr(key, value);
    }
}
