package com.findit.server.application.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "구글·카카오 로그인 시작 요청")
public record OAuthStartRequest(
    @Schema(description = "프론트 콜백 주소", example = "https://findit.example/auth/callback/google", required = true)
    @NotBlank(message = "redirectUri 는 필수입니다")
    String redirectUri
) {
}
