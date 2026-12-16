package com.findit.server.application.profile.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "닉네임 사용 가능 여부")
public record NicknameAvailabilityResponse(
    @Schema(description = "다른 사용자가 쓰고 있지 않으면 true. 로그인한 사용자 본인의 닉네임은 true") boolean available
) {
}
