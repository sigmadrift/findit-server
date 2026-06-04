package com.findit.server.application.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "비밀번호 재설정 확정 요청")
public record PasswordResetConfirmRequest(
    @Schema(description = "이메일로 받은 재설정 토큰", required = true)
    @NotBlank(message = "토큰은 필수입니다")
    String token,

    @Schema(description = "새 비밀번호", required = true)
    @NotBlank(message = "새 비밀번호는 필수입니다")
    @Size(min = 8, max = 100, message = "비밀번호는 8자 이상 100자 이하여야 합니다")
    String newPassword
) {
}
