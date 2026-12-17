package com.findit.server.application.profile.dto;

import com.findit.server.domain.profile.Profile;
import io.swagger.v3.oas.annotations.media.Schema;

/** 누구에게나 보이는 프로필. 이메일·지역·키워드는 본인만 GET /api/auth/me 로 받는다. */
@Schema(description = "공개 프로필")
public record PublicProfileResponse(
    @Schema(description = "프로필 ID(=사용자 ID, UUID)") String id,
    @Schema(description = "닉네임") String nickname,
    @Schema(description = "아바타 URL") String avatarUrl
) {

    public static PublicProfileResponse fromEntity(Profile profile) {
        return new PublicProfileResponse(profile.getId(), profile.getNickname(), profile.getAvatarUrl());
    }
}
