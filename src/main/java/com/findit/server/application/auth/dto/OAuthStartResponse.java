package com.findit.server.application.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "구글·카카오 로그인 시작 응답")
public record OAuthStartResponse(
    @Schema(description = "브라우저를 보낼 제공자 인가 주소") String authorizationUrl,
    @Schema(description = "서버가 서명한 state. 10분 뒤 만료된다.") String state
) {
}
