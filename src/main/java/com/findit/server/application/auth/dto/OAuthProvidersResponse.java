package com.findit.server.application.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "켜져 있는 로그인 제공자")
public record OAuthProvidersResponse(
    @Schema(description = "제공자 ID", example = "[\"google\", \"kakao\"]") List<String> providers
) {
}
