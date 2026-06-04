package com.findit.server.application.profile.dto;

import com.findit.server.domain.profile.Profile;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;

@Schema(description = "프로필 정보")
public record ProfileResponse(
    @Schema(description = "프로필 ID(=사용자 ID, UUID)") String id,
    @Schema(description = "이메일") String email,
    @Schema(description = "닉네임") String nickname,
    @Schema(description = "시/도") String state,
    @Schema(description = "군/구") String city,
    @Schema(description = "관심 키워드(쉼표 구분)") String keywords,
    @Schema(description = "아바타 URL") String avatarUrl,
    @Schema(description = "생성 시각") LocalDateTime createdAt,
    @Schema(description = "수정 시각") LocalDateTime updatedAt
) {

    public static ProfileResponse fromEntity(Profile profile) {
        if (profile == null) {
            return null;
        }
        return new ProfileResponse(
            profile.getId(),
            profile.getEmail(),
            profile.getNickname(),
            profile.getState(),
            profile.getCity(),
            profile.getKeywords(),
            profile.getAvatarUrl(),
            profile.getCreatedAt(),
            profile.getUpdatedAt()
        );
    }
}
