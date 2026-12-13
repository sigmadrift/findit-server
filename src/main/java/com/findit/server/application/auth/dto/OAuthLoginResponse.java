package com.findit.server.application.auth.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "구글·카카오 로그인 응답. 이메일 로그인 응답에 isNewUser 를 더한 것이다.")
public record OAuthLoginResponse(
    @JsonUnwrapped AuthTokenResponse tokens,
    @Schema(description = "이번 로그인으로 사용자가 새로 만들어졌는지") @JsonProperty("isNewUser") boolean isNewUser
) {
}
