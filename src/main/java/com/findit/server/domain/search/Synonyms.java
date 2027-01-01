package com.findit.server.domain.search;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 같은 물건이나 색을 가리키는 낱말 묶음. 검색어가 묶음의 한 낱말과 똑같으면 묶음 전체로 찾는다.
 * 수집한 자료는 색을 "블랙(검정)", "화이트(흰)" 처럼 적고 물건 이름은 기관마다 다르게 적는다.
 * 한 글자 낱말과 뜻이 넓은 낱말(백, 키, 돈)은 엉뚱한 물건까지 끌어와 넣지 않는다.
 */
public final class Synonyms {

    static final List<List<String>> PRODUCTS = List.of(
        List.of("휴대폰", "핸드폰", "스마트폰", "휴대전화"),
        List.of("아이폰", "iphone"),
        List.of("갤럭시", "galaxy"),
        List.of("아이패드", "ipad"),
        List.of("에어팟", "airpods", "airpod"),
        List.of("버즈", "buds"),
        List.of("맥북", "macbook"),
        List.of("노트북", "랩탑", "laptop"),
        List.of("애플워치", "apple watch", "applewatch"),
        List.of("백팩", "배낭", "책가방"),
        List.of("신분증", "주민등록증", "민증"),
        List.of("면허증", "운전면허"),
        List.of("여권", "passport"),
        List.of("차키", "차열쇠", "자동차열쇠", "자동차키", "스마트키"),
        List.of("체크카드", "신용카드"));

    static final List<List<String>> COLORS = List.of(
        List.of("검정", "검정색", "검은", "검은색", "까만", "까만색", "블랙", "black"),
        List.of("흰", "흰색", "하얀", "하얀색", "화이트", "white"),
        List.of("회색", "그레이", "gray", "grey"),
        List.of("파랑", "파란", "파란색", "파랑색", "블루", "blue"),
        List.of("빨강", "빨간", "빨간색", "빨강색", "레드", "red"),
        List.of("노랑", "노란", "노란색", "노랑색", "옐로우", "엘로우", "yellow"),
        List.of("초록", "초록색", "녹색", "그린", "green"),
        List.of("분홍", "분홍색", "핑크", "pink"),
        List.of("갈색", "브라운", "brown"),
        List.of("보라", "보라색", "퍼플", "purple"),
        List.of("주황", "주황색", "오렌지", "orange"));

    private static final Map<String, List<String>> BY_WORD = new HashMap<>();

    static {
        for (List<List<String>> groups : List.of(PRODUCTS, COLORS)) {
            for (List<String> group : groups) {
                for (String word : group) {
                    if (BY_WORD.put(word, group) != null) {
                        throw new IllegalStateException("두 묶음에 든 낱말: " + word);
                    }
                }
            }
        }
    }

    private Synonyms() {
    }

    /** 소문자 낱말 하나를 받아 함께 찾을 낱말들을 준다. 묶음에 없으면 그 낱말 하나다. */
    public static List<String> of(String word) {
        return BY_WORD.getOrDefault(word, List.of(word));
    }
}
