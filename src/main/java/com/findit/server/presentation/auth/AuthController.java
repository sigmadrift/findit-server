package com.findit.server.presentation.auth;

import com.findit.server.application.auth.AuthApplicationService;
import com.findit.server.application.auth.PasswordResetService;
import com.findit.server.application.auth.dto.AuthTokenResponse;
import com.findit.server.application.auth.dto.AuthUser;
import com.findit.server.application.auth.dto.ChangePasswordRequest;
import com.findit.server.application.auth.dto.LoginRequest;
import com.findit.server.application.auth.dto.PasswordResetConfirmRequest;
import com.findit.server.application.auth.dto.PasswordResetRequest;
import com.findit.server.application.auth.dto.RefreshRequest;
import com.findit.server.application.auth.dto.SignUpRequest;
import com.findit.server.application.common.ApiResponse;
import com.findit.server.domain.user.Viewer;
import io.micrometer.core.annotation.Timed;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Tag(name = "Auth", description = "인증 API")
@Validated
@Timed(value = "api.auth", description = "Auth API timer")
public class AuthController {

    private final AuthApplicationService authService;
    private final PasswordResetService passwordResetService;

    @PostMapping("/signup")
    @Operation(summary = "회원가입", description = "이메일/비밀번호로 가입하고 토큰을 발급합니다.")
    public ResponseEntity<ApiResponse<AuthTokenResponse>> signUp(
            @RequestBody @Valid SignUpRequest request) {
        AuthTokenResponse tokens = authService.signUp(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("회원가입 성공", tokens));
    }

    @PostMapping("/login")
    @Operation(summary = "로그인", description = "이메일/비밀번호로 로그인하고 토큰을 발급합니다.")
    public ResponseEntity<ApiResponse<AuthTokenResponse>> login(
            @RequestBody @Valid LoginRequest request) {
        return ResponseEntity.ok(ApiResponse.success("로그인 성공", authService.login(request)));
    }

    @PostMapping("/refresh")
    @Operation(summary = "토큰 재발급", description = "리프레시 토큰으로 새 토큰을 발급합니다.")
    public ResponseEntity<ApiResponse<AuthTokenResponse>> refresh(
            @RequestBody @Valid RefreshRequest request) {
        return ResponseEntity.ok(ApiResponse.success(authService.refresh(request.refreshToken())));
    }

    @GetMapping("/me")
    @Operation(summary = "내 정보 조회", description = "현재 로그인한 사용자 정보를 조회합니다.")
    public ResponseEntity<ApiResponse<AuthUser>> me(Viewer viewer) {
        return ResponseEntity.ok(ApiResponse.success(authService.getMe(viewer)));
    }

    @PostMapping("/logout")
    @Operation(summary = "로그아웃", description = "토큰 버전을 증가시켜 발급된 토큰을 무효화합니다.")
    public ResponseEntity<ApiResponse<Void>> logout(@AuthenticationPrincipal String userId) {
        authService.logout(userId);
        return ResponseEntity.ok(ApiResponse.success("로그아웃 성공", null));
    }

    @PatchMapping("/password")
    @Operation(summary = "비밀번호 변경", description = "로그인 상태에서 현재 비밀번호 확인 후 변경합니다.")
    public ResponseEntity<ApiResponse<Void>> changePassword(
            @AuthenticationPrincipal String userId,
            @RequestBody @Valid ChangePasswordRequest request) {
        authService.changePassword(userId, request);
        return ResponseEntity.ok(ApiResponse.success("비밀번호 변경 성공", null));
    }

    @DeleteMapping("/me")
    @Operation(summary = "회원 탈퇴", description = "현재 사용자 계정과 프로필을 삭제합니다.")
    public ResponseEntity<ApiResponse<Void>> deleteAccount(@AuthenticationPrincipal String userId) {
        authService.deleteAccount(userId);
        return ResponseEntity.ok(ApiResponse.success("회원 탈퇴 성공", null));
    }

    @PostMapping("/request-password-reset")
    @Operation(summary = "비밀번호 재설정 메일 발송",
        description = "가입 이메일로 재설정 링크를 보냅니다. 사용자 존재 여부와 무관하게 성공 응답합니다.")
    public ResponseEntity<ApiResponse<Void>> requestPasswordReset(
            @RequestBody @Valid PasswordResetRequest request) {
        passwordResetService.requestReset(request);
        return ResponseEntity.ok(ApiResponse.success("재설정 메일을 발송했습니다.", null));
    }

    @PostMapping("/reset-password")
    @Operation(summary = "비밀번호 재설정 확정", description = "메일로 받은 토큰과 새 비밀번호로 변경합니다.")
    public ResponseEntity<ApiResponse<Void>> resetPassword(
            @RequestBody @Valid PasswordResetConfirmRequest request) {
        passwordResetService.confirmReset(request);
        return ResponseEntity.ok(ApiResponse.success("비밀번호가 변경되었습니다.", null));
    }
}
