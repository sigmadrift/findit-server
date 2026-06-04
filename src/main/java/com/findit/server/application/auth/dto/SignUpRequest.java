package com.findit.server.application.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "회원가입 요청")
public record SignUpRequest(
    @Schema(description = "이메일", example = "user@example.com", required = true)
    @NotBlank(message = "이메일은 필수입니다")
    @Email(message = "이메일 형식이 올바르지 않습니다")
    String email,

    @Schema(description = "비밀번호", example = "password123", required = true)
    @NotBlank(message = "비밀번호는 필수입니다")
    @Size(min = 8, max = 100, message = "비밀번호는 8자 이상 100자 이하여야 합니다")
    String password,

    @Schema(description = "닉네임", example = "길동")
    @Size(max = 100, message = "닉네임은 100자를 초과할 수 없습니다")
    String nickname,

    @Schema(description = "시/도", example = "서울특별시")
    @Size(max = 100)
    String state,

    @Schema(description = "군/구", example = "강남구")
    @Size(max = 100)
    String city
) {
}
