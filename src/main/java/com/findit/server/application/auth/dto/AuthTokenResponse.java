package com.findit.server.application.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "인증 토큰 응답")
public record AuthTokenResponse(
    @Schema(description = "액세스 토큰") String accessToken,
    @Schema(description = "리프레시 토큰") String refreshToken,
    @Schema(description = "토큰 타입", example = "Bearer") String tokenType,
    @Schema(description = "액세스 토큰 만료(초)") long expiresIn,
    @Schema(description = "사용자 정보") AuthUser user
) {

    public static AuthTokenResponse of(String accessToken, String refreshToken, long expiresIn,
                                       AuthUser user) {
        return new AuthTokenResponse(accessToken, refreshToken, "Bearer", expiresIn, user);
    }
}
