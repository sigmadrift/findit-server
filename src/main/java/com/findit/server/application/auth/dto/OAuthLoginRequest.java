package com.findit.server.application.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "구글·카카오 로그인 요청. 제공자가 콜백 주소로 돌려준 code 와 state 를 그대로 보낸다.")
public record OAuthLoginRequest(
    @Schema(description = "인가 코드", required = true)
    @NotBlank(message = "code 는 필수입니다")
    String code,

    @Schema(description = "start 가 준 state", required = true)
    @NotBlank(message = "state 는 필수입니다")
    String state,

    @Schema(description = "start 에 보낸 것과 같은 콜백 주소", required = true)
    @NotBlank(message = "redirectUri 는 필수입니다")
    String redirectUri
) {
}
