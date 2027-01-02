package com.findit.server.application.auth.dto;

import com.findit.server.domain.profile.Profile;
import com.findit.server.domain.user.User;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "인증 사용자 정보(프로필 포함)")
public record AuthUser(
    @Schema(description = "사용자 ID(UUID)") String id,
    @Schema(description = "이메일") String email,
    @Schema(description = "닉네임") String nickname,
    @Schema(description = "시/도") String state,
    @Schema(description = "군/구") String city,
    @Schema(description = "관심 키워드") String keywords,
    @Schema(description = "아바타 URL") String avatarUrl,
    @Schema(description = "비밀번호가 있는지. 소셜 계정으로만 가입했으면 false") boolean hasPassword,
    @Schema(description = "관리자인지") boolean admin
) {

    public static AuthUser of(User user, Profile profile, boolean admin) {
        if (profile == null) {
            return new AuthUser(user.getId(), user.getEmail(), null, null, null, null, null, user.hasPassword(),
                admin);
        }
        return new AuthUser(
            user.getId(),
            user.getEmail(),
            profile.getNickname(),
            profile.getState(),
            profile.getCity(),
            profile.getKeywords(),
            profile.getAvatarUrl(),
            user.hasPassword(),
            admin
        );
    }
}
