package com.findit.server.domain.search;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * 분실 신고 한 건에서 뽑은, 닮은 습득물을 찾을 단서와 그 배점.
 * 신고에는 색 칸이 없고 이름은 "빈폴지갑", "에어팟프로2" 처럼 붙여 쓰는 일이 많아 여기서 풀어낸다.
 *
 * @param category      소분류까지 적힌 분류 전체. 소분류가 "기타…" 이거나 없으면 null
 * @param majorCategory 대분류. "기타물품" 이면 null
 * @param color         색을 모르면 null
 * @param words         상표·모델처럼 이 물건을 가려내는 낱말
 */
public record LostItemClues(String category, String majorCategory, Color color, List<Word> words) {

    public static final int SAME_CATEGORY = 3;
    public static final int SAME_MAJOR_CATEGORY = 1;
    public static final int SAME_COLOR = 2;
    public static final int SAME_WORD = 3;
    /** 점수에 넣는 낱말 수. 이름이 길다고 분류와 색을 이기지 못하게 한다. 더 맞은 낱말은 동점일 때만 쓴다. */
    public static final int MAX_COUNTED_WORDS = 2;
    /** 대분류만 같은 물건은 여기에 못 미친다. */
    public static final int MIN_SCORE = 3;

    /**
     * @param text     화면에 보일 낱말
     * @param variants 습득물 이름에 이 가운데 하나라도 들어 있으면 같은 낱말로 본다. 모두 소문자다
     */
    public record Word(String text, List<String> variants) {
    }

    /**
     * 같은 색을 가리키는 낱말 묶음을 찾는 정규식 둘. 자바와 PostgreSQL 에서 똑같이 읽힌다.
     *
     * @param inColorName 습득물 색 칸("블랙(검정)")에 쓴다. 색 이름만 적힌 칸이라 가려낼 것이 없고, 훨씬 빠르다
     * @param inText      물건 이름이나 신고 문장에 쓴다. "블루투스", "credit" 을 색으로 읽지 않는다
     */
    public record Color(String inColorName, String inText) {

        private static Color of(List<String> words) {
            List<String> longestFirst = words.stream()
                .sorted(Comparator.comparingInt(String::length).reversed())
                .toList();
            return new Color(
                String.join("|", longestFirst),
                longestFirst.stream()
                    .map(word -> word.matches("[a-z]+") ? "(?<![a-z])" + word + "(?![a-z])" : word)
                    .collect(Collectors.joining("|", NOT_COLOR + "(?:", ")")));
        }
    }

    private static final String UNINFORMATIVE = "기타";

    /** 색 이름이 들어 있지만 색이 아닌 낱말. */
    private static final String NOT_COLOR = "(?!블루투스|블랙야크|블랙박스|블랙베리|보라매)";

    /** 습득물 색 칸의 공식 이름과 신고에 자주 적는 이름 가운데 검색 동의어에 없는 것. 검색 결과가 바뀌지 않게 여기에만 둔다. */
    private static final Map<String, List<String>> MORE_COLOR_WORDS = Map.of(
        "파랑", List.of("네이비", "남색", "하늘색"),
        "빨강", List.of("알리자린"),
        "초록", List.of("에메랄드", "샤르트뢰즈"),
        "분홍", List.of("퓨시아", "마젠타", "자홍"),
        "보라", List.of("바이올렛"));

    private static final Map<Color, Pattern> COLORS = Stream.concat(
            Synonyms.COLORS.stream().map(group -> Stream.concat(
                group.stream(), MORE_COLOR_WORDS.getOrDefault(group.get(0), List.of()).stream()).toList()),
            Stream.of(
                List.of("코발트", "청록", "터키오이스"),
                List.of("실버", "(?<!검)은색"),
                List.of("코럴", "코랄", "산호")))
        .map(Color::of)
        .collect(Collectors.toMap(Function.identity(), color -> Pattern.compile(color.inText())));

    private static final Pattern ANY_COLOR = Pattern.compile(
        COLORS.keySet().stream().map(Color::inText).collect(Collectors.joining("|", "(?:", ")")) + "(?:색상|색|컬러)?");

    /** 물건을 가려내지 못하는 낱말. */
    private static final Set<String> FILLER = Set.of(
        "분실", "분실물", "분실신고", "물건", "물품", "제품", "기타", "색상", "컬러", "진한", "연한", "다크",
        "남성", "남성용", "남자", "여성", "여성용", "여자", "차량", "자동차", "전면", "세대", "만원", "현금", "카드",
        "브랜드", "불상", "계열", "안에", "있는", "있음", "포함", "들어있는",
        "프로", "프로맥스", "맥스", "미니", "플러스", "울트라", "pro", "max");

    /** 앞말을 떼면 다른 물건이 된다. "카드지갑" 을 "카드" 로 줄이면 신용카드가 모두 걸린다. */
    private static final String COMPOUND_HEAD = "카드|동전|명함|여권|서류|노트북|반|장|중";
    private static final Pattern COMPOUND = Pattern.compile("(.*?)(" + COMPOUND_HEAD + ")(지갑|가방)");
    private static final Pattern SPACED_COMPOUND =
        Pattern.compile("(?<![가-힣])(" + COMPOUND_HEAD + ")\\s+(?=지갑|가방)");

    private static final String PRODUCT = Synonyms.PRODUCTS.stream().flatMap(List::stream)
        .sorted(Comparator.comparingInt(String::length).reversed())
        .map(Pattern::quote)
        .collect(Collectors.joining("|"));
    private static final Pattern HAS_PRODUCT = Pattern.compile("(.*?)(" + PRODUCT + ")(.*)");
    /** "아이폰 15", "에어팟프로". 숫자나 "프로" 만으로는 아무 물건에나 맞아 앞의 제품과 묶는다. "1개" 는 모델이 아니다. */
    private static final Pattern MODEL = Pattern.compile(
        "(" + PRODUCT + ")\\s*(\\d{1,2}(?![\\d개대점장])|프로|맥스|미니|플러스|울트라)");

    /** 원본에는 괄호가 "&#40;" 로 적힌 이름이 섞여 있다. */
    private static final Pattern HTML_ENTITY = Pattern.compile("&#?[a-z0-9]+;");
    private static final Pattern NOT_WORD = Pattern.compile("[^가-힣a-z0-9]+");
    private static final Pattern SCRIPT_CHANGE = Pattern.compile("(?<=[가-힣])(?=[a-z0-9])|(?<=[a-z0-9])(?=[가-힣])");

    public static LostItemClues of(String name, String category, String subject) {
        String lowerName = name == null ? "" : HTML_ENTITY.matcher(name.toLowerCase(Locale.ROOT)).replaceAll(" ");
        String[] levels = category.split(" > ", 2);
        boolean minorKnown = levels.length == 2 && !levels[1].startsWith(UNINFORMATIVE);
        return new LostItemClues(
            minorKnown ? category : null,
            levels[0].startsWith(UNINFORMATIVE) ? null : levels[0],
            colorIn(lowerName)
                .or(() -> colorIn(subject == null ? "" : subject.toLowerCase(Locale.ROOT)))
                .orElse(null),
            wordsIn(lowerName, category.toLowerCase(Locale.ROOT)));
    }

    /** 가장 앞에 나온 색. */
    private static Optional<Color> colorIn(String text) {
        Color first = null;
        int firstAt = text.length();
        for (Map.Entry<Color, Pattern> color : COLORS.entrySet()) {
            Matcher matcher = color.getValue().matcher(text);
            if (matcher.find() && matcher.start() < firstAt) {
                first = color.getKey();
                firstAt = matcher.start();
            }
        }
        return Optional.ofNullable(first);
    }

    private static List<Word> wordsIn(String name, String category) {
        List<String> categoryWords = NOT_WORD.splitAsStream(category)
            .filter(word -> word.length() > 1 && !word.startsWith(UNINFORMATIVE))
            .toList();
        String text = SPACED_COMPOUND.matcher(ANY_COLOR.matcher(name).replaceAll(" ")).replaceAll("$1");

        // 뜻이 같은 낱말은 한 번만 센다.
        Map<List<String>, Word> words = new LinkedHashMap<>();
        for (String token : NOT_WORD.split(text)) {
            for (String part : SCRIPT_CHANGE.split(token)) {
                for (String word : unglue(part, categoryWords)) {
                    if (isDistinctive(word, categoryWords)) {
                        List<String> variants = variantsOf(word);
                        words.putIfAbsent(variants, new Word(word, variants));
                    }
                }
            }
        }
        Matcher model = MODEL.matcher(text);
        while (model.find()) {
            String number = model.group(2);
            List<String> variants = Synonyms.of(model.group(1)).stream()
                .flatMap(product -> Stream.of(product + number, product + " " + number))
                .toList();
            words.putIfAbsent(variants, new Word(model.group(1) + number, variants));
        }
        return words.values().stream().limit(ItemSearch.MAX_TERMS).toList();
    }

    /** 붙여 쓴 낱말을 나눈다. 빈폴카드지갑 → 빈폴 + 카드지갑, 삼성휴대폰케이스 → 삼성 + 휴대폰 + 케이스, 빈폴지갑 → 빈폴. */
    private static List<String> unglue(String token, List<String> categoryWords) {
        Matcher compound = COMPOUND.matcher(token);
        if (compound.matches()) {
            return List.of(compound.group(1), compound.group(2) + compound.group(3));
        }
        Matcher product = HAS_PRODUCT.matcher(token);
        if (product.matches()) {
            return List.of(product.group(1), product.group(2), product.group(3));
        }
        return List.of(categoryWords.stream()
            .flatMap(word -> Synonyms.of(word).stream())
            .filter(token::endsWith)
            .max(Comparator.comparingInt(String::length))
            .map(word -> token.substring(0, token.length() - word.length()))
            .orElse(token));
    }

    private static boolean isDistinctive(String word, List<String> categoryWords) {
        return word.length() > 1
            && !word.chars().allMatch(Character::isDigit)
            && !FILLER.contains(word)
            && Synonyms.of(word).stream().noneMatch(same -> categoryWords.stream().anyMatch(c -> c.contains(same)));
    }

    private static List<String> variantsOf(String word) {
        Matcher compound = COMPOUND.matcher(word);
        return compound.matches() && compound.group(1).isEmpty()
            ? List.of(word, compound.group(2) + " " + compound.group(3))
            : Synonyms.of(word);
    }
}
