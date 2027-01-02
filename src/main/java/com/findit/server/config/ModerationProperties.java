package com.findit.server.config;

import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * 게시판 운영 설정.
 *
 * @param autoHideReports 판정되지 않은 신고가 이만큼 쌓이면 글이나 댓글을 숨긴다.
 * @param adminEmails     관리자 이메일. 소유가 확인된 계정만 관리자가 된다({@code AdminAccess}).
 */
@ConfigurationProperties(prefix = "moderation")
public record ModerationProperties(@DefaultValue("3") int autoHideReports, Set<String> adminEmails) {

    public ModerationProperties {
        if (autoHideReports < 1) {
            throw new IllegalArgumentException("moderation.auto-hide-reports 는 1 이상이어야 합니다.");
        }
        adminEmails = adminEmails == null ? Set.of() : adminEmails.stream()
            .map(email -> email.trim().toLowerCase(Locale.ROOT))
            .filter(email -> !email.isEmpty())
            .collect(Collectors.toUnmodifiableSet());
    }
}
