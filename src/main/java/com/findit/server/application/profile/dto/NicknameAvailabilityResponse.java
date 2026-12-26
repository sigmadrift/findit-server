package com.findit.server.application.profile.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "닉네임 사용 가능 여부")
public record NicknameAvailabilityResponse(
    @Schema(description = "쓸 수 있으면 true. 로그인한 사용자 본인의 닉네임은 true") boolean available,
    @Schema(description = "쓸 수 없는 이유. 쓸 수 있으면 null") String message
) {
}
