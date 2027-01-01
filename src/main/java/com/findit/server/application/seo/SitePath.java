package com.findit.server.application.seo;

import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;
import org.springframework.web.util.UriUtils;

/** 프론트 화면의 경로. 이름은 자바스크립트의 encodeURIComponent 와 글자 하나까지 같게 인코딩한다. */
public final class SitePath {

    /** 경로에 넣으면 Tomcat 이나 Spring Security 방화벽이 인코딩돼 있어도 400 으로 막는 글자. */
    private static final Pattern REJECTED_IN_PATH = Pattern.compile("[/\\\\%;\\p{Cntrl}\\u2028\\u2029]");

    private SitePath() {
    }

    public static String place(String name) {
        return "/place/" + encode(name);
    }

    public static String category(String name) {
        return "/category/" + encode(name);
    }

    public static String foundItem(String atcId) {
        return "/getlist/detail/" + encode(atcId);
    }

    /** 이 이름의 페이지를 주소로 열 수 있는지. */
    public static boolean canCarry(String name) {
        return !REJECTED_IN_PATH.matcher(name).find();
    }

    private static String encode(String value) {
        return UriUtils.encode(value, StandardCharsets.UTF_8)
            .replace("%21", "!").replace("%27", "'").replace("%28", "(").replace("%29", ")").replace("%2A", "*");
    }
}
