package com.findit.server.application.auth;

import com.findit.server.application.auth.dto.AuthTokenResponse;
import com.findit.server.application.auth.dto.AuthUser;
import com.findit.server.application.auth.dto.ChangePasswordRequest;
import com.findit.server.application.auth.dto.LoginRequest;
import com.findit.server.application.auth.dto.SignUpRequest;
import com.findit.server.config.security.JwtTokenProvider;
import com.findit.server.domain.profile.Profile;
import com.findit.server.domain.profile.ProfileRepository;
import com.findit.server.domain.user.User;
import com.findit.server.domain.user.UserRepository;
import com.findit.server.exception.InvalidRequestException;
import com.findit.server.exception.ResourceNotFoundException;
import com.findit.server.exception.UnauthorizedException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 회원가입 / 로그인 / 토큰 재발급 / 내 정보 / 비밀번호 변경.
 */
@Service
@RequiredArgsConstructor
public class AuthApplicationService {

    private final UserRepository userRepository;
    private final ProfileRepository profileRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider tokenProvider;

    @Transactional
    public AuthTokenResponse signUp(SignUpRequest request) {
        String email = normalizeEmail(request.email());
        if (userRepository.existsByEmail(email)) {
            throw new InvalidRequestException("이미 가입된 이메일입니다.");
        }
        User user = userRepository.save(
            User.create(email, passwordEncoder.encode(request.password())));

        Profile profile = profileRepository.save(Profile.create(
            user.getId(), email, request.nickname(), request.state(), request.city(),
            "", null));

        return issueTokens(user, profile);
    }

    @Transactional(readOnly = true)
    public AuthTokenResponse login(LoginRequest request) {
        String email = normalizeEmail(request.email());
        User user = userRepository.findByEmail(email)
            .orElseThrow(() -> new UnauthorizedException("이메일 또는 비밀번호가 올바르지 않습니다."));
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new UnauthorizedException("이메일 또는 비밀번호가 올바르지 않습니다.");
        }
        Profile profile = profileRepository.findById(user.getId()).orElse(null);
        return issueTokens(user, profile);
    }

    /** 리프레시 토큰으로 새 액세스/리프레시 토큰을 발급한다. */
    @Transactional(readOnly = true)
    public AuthTokenResponse refresh(String refreshToken) {
        String userId = tokenProvider.validateRefreshTokenAndGetUserId(refreshToken);
        if (userId == null) {
            throw new UnauthorizedException("유효하지 않은 리프레시 토큰입니다.");
        }
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new UnauthorizedException("사용자를 찾을 수 없습니다."));
        Integer tokenVersion = tokenProvider.getTokenVersion(refreshToken, true);
        if (tokenVersion == null || tokenVersion != user.getTokenVersion()) {
            throw new UnauthorizedException("만료되었거나 폐기된 리프레시 토큰입니다.");
        }
        Profile profile = profileRepository.findById(userId).orElse(null);
        return issueTokens(user, profile);
    }

    /** 로그아웃: 토큰 버전을 증가시켜 발급된 모든 토큰을 무효화한다. userId가 null이면 무시한다. */
    @Transactional
    public void logout(String userId) {
        if (userId == null) {
            return;
        }
        userRepository.findById(userId).ifPresent(user -> {
            user.invalidateTokens();
            userRepository.save(user);
        });
    }

    @Transactional(readOnly = true)
    public AuthUser getMe(String userId) {
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));
        Profile profile = profileRepository.findById(userId).orElse(null);
        return AuthUser.of(user, profile);
    }

    /** 회원 탈퇴: 프로필과 사용자 계정을 함께 삭제한다. */
    @Transactional
    public void deleteAccount(String userId) {
        if (userRepository.findById(userId).isEmpty()) {
            throw new ResourceNotFoundException("User", "id", userId);
        }
        if (profileRepository.findById(userId).isPresent()) {
            profileRepository.deleteById(userId);
        }
        userRepository.deleteById(userId);
    }

    @Transactional
    public void changePassword(String userId, ChangePasswordRequest request) {
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new InvalidRequestException("현재 비밀번호가 올바르지 않습니다.");
        }
        user.changePassword(passwordEncoder.encode(request.newPassword()));
        user.invalidateTokens();
        userRepository.save(user);
    }

    private AuthTokenResponse issueTokens(User user, Profile profile) {
        String accessToken = tokenProvider.createAccessToken(
            user.getId(), user.getEmail(), user.getTokenVersion());
        String refreshToken = tokenProvider.createRefreshToken(
            user.getId(), user.getTokenVersion());
        return AuthTokenResponse.of(accessToken, refreshToken,
            tokenProvider.getAccessExpiresInSeconds(), AuthUser.of(user, profile));
    }

    private String normalizeEmail(String email) {
        if (email == null || email.isBlank()) {
            throw new InvalidRequestException("이메일은 필수입니다.");
        }
        return email.trim().toLowerCase();
    }
}
