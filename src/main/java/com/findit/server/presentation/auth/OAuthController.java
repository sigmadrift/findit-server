package com.findit.server.presentation.auth;

import com.findit.server.application.auth.OAuthLoginService;
import com.findit.server.application.auth.dto.OAuthLoginRequest;
import com.findit.server.application.auth.dto.OAuthLoginResponse;
import com.findit.server.application.auth.dto.OAuthProvidersResponse;
import com.findit.server.application.auth.dto.OAuthStartRequest;
import com.findit.server.application.auth.dto.OAuthStartResponse;
import com.findit.server.application.common.ApiResponse;
import io.micrometer.core.annotation.Timed;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth/oauth")
@RequiredArgsConstructor
@Tag(name = "Auth", description = "인증 API")
@Validated
@Timed(value = "api.auth", description = "Auth API timer")
public class OAuthController {

    private final OAuthLoginService oauthLoginService;

    @GetMapping("/providers")
    @Operation(summary = "로그인 제공자 목록", description = "설정이 채워져 켜진 제공자(google, kakao)만 돌려줍니다.")
    public ResponseEntity<ApiResponse<OAuthProvidersResponse>> providers() {
        return ResponseEntity.ok(ApiResponse.success(oauthLoginService.providers()));
    }

    @PostMapping("/{provider}/start")
    @Operation(summary = "제공자 로그인 시작",
        description = "제공자 인가 주소와 10분짜리 state 를 돌려줍니다. 꺼진 제공자는 404, 허용되지 않은 콜백 주소는 400 입니다.")
    public ResponseEntity<ApiResponse<OAuthStartResponse>> start(
            @PathVariable String provider,
            @RequestBody @Valid OAuthStartRequest request) {
        return ResponseEntity.ok(ApiResponse.success(oauthLoginService.start(provider, request.redirectUri())));
    }

    @PostMapping("/{provider}/login")
    @Operation(summary = "제공자 로그인",
        description = "인가 코드로 로그인하고 토큰을 발급합니다. 처음이면 사용자를 만들고 isNewUser=true 입니다. "
            + "state·콜백 주소 오류는 400, 제공자가 코드를 거부하면 401, 제공자 장애는 502 입니다.")
    public ResponseEntity<ApiResponse<OAuthLoginResponse>> login(
            @PathVariable String provider,
            @RequestBody @Valid OAuthLoginRequest request) {
        return ResponseEntity.ok(ApiResponse.success("로그인 성공", oauthLoginService.login(provider, request)));
    }
}
