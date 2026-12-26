package com.findit.server.domain.profile;

import com.findit.server.exception.InvalidRequestException;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * 규칙을 통과한 닉네임. key 는 같은 닉네임인지 비교하는 값으로, 대소문자와 {@code _ -} 를 무시한다.
 * "Admin_1" 과 "admin1" 은 같은 닉네임이다.
 */
public record Nickname(String value, String key) {

    public static final int MIN_LENGTH = 2;
    public static final int MAX_LENGTH = 16;

    private static final Pattern ALLOWED = Pattern.compile("[가-힣A-Za-z0-9_-]+");

    /** 운영진이나 기관으로 보이게 하는 낱말. key 에 들어 있으면 쓸 수 없다. */
    private static final List<String> RESERVED = List.of(
        "운영자", "운영진", "관리자", "고객센터", "공식", "찾아줘", "탈퇴한사용자",
        "경찰", "지구대", "파출소", "유실물센터",
        "admin", "official", "moderator", "staff", "system", "support", "findit");

    /** 쓸 수 없는 이유. 쓸 수 있으면 비어 있다. */
    public static Optional<String> rejection(String raw) {
        String value = raw == null ? "" : raw.strip();
        int length = value.codePointCount(0, value.length());
        if (length < MIN_LENGTH || length > MAX_LENGTH) {
            return Optional.of("닉네임은 " + MIN_LENGTH + "자 이상 " + MAX_LENGTH + "자 이하로 정해 주세요.");
        }
        if (!ALLOWED.matcher(value).matches()) {
            return Optional.of("닉네임에는 한글, 영문, 숫자, 밑줄(_), 붙임표(-)만 쓸 수 있습니다.");
        }
        String key = keyOf(value);
        if (key.isEmpty()) {
            return Optional.of("닉네임에 글자나 숫자를 넣어 주세요.");
        }
        if (RESERVED.stream().anyMatch(key::contains)) {
            return Optional.of("운영진이나 기관으로 보일 수 있는 닉네임은 쓸 수 없습니다.");
        }
        return Optional.empty();
    }

    public static Nickname parse(String raw) {
        rejection(raw).ifPresent(reason -> {
            throw new InvalidRequestException(reason);
        });
        String value = raw.strip();
        return new Nickname(value, keyOf(value));
    }

    private static String keyOf(String value) {
        return value.toLowerCase(Locale.ROOT).replace("_", "").replace("-", "");
    }
}
