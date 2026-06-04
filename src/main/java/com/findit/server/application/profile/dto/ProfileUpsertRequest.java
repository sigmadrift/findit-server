package com.findit.server.application.profile.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

/**
 * 프로필 생성/수정 요청. 모든 필드 선택적이며, PATCH 시 null 필드는 변경하지 않는다.
 * 대상 프로필 ID는 인증 토큰의 사용자 ID를 사용한다(본인만 수정 가능).
 */
@Schema(description = "프로필 생성/수정 요청")
public record ProfileUpsertRequest(
    @Schema(description = "이메일")
    @Size(max = 255) String email,

    @Schema(description = "닉네임")
    @Size(max = 100) String nickname,

    @Schema(description = "시/도")
    @Size(max = 100) String state,

    @Schema(description = "군/구")
    @Size(max = 100) String city,

    @Schema(description = "관심 키워드(쉼표 구분)")
    String keywords,

    @Schema(description = "아바타 URL")
    @Size(max = 500) String avatarUrl
) {
}
