package com.findit.server.application.auth;

import com.findit.server.application.auth.dto.AuthTokenResponse;
import com.findit.server.application.auth.dto.AuthUser;
import com.findit.server.application.auth.dto.ChangePasswordRequest;
import com.findit.server.application.auth.dto.LoginRequest;
import com.findit.server.application.auth.dto.OAuthLoginResponse;
import com.findit.server.application.auth.dto.SignUpRequest;
import com.findit.server.config.security.JwtTokenProvider;
import com.findit.server.application.profile.ProfileApplicationService;
import com.findit.server.domain.profile.Nickname;
import com.findit.server.domain.profile.Profile;
import com.findit.server.domain.profile.ProfileRepository;
import com.findit.server.domain.user.User;
import com.findit.server.domain.user.UserIdentity;
import com.findit.server.domain.user.UserIdentityRepository;
import com.findit.server.domain.user.UserRepository;
import com.findit.server.domain.user.Viewer;
import com.findit.server.exception.InvalidRequestException;
import com.findit.server.exception.ResourceNotFoundException;
import com.findit.server.exception.UnauthorizedException;
import com.findit.server.infrastructure.persistence.user.AccountEraser;
import com.findit.server.infrastructure.storage.LocalFileStorageService;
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
    private final UserIdentityRepository identityRepository;
    private final ProfileRepository profileRepository;
    private final ProfileApplicationService profileService;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider tokenProvider;
    private final AccountEraser accountEraser;
    private final AdminAccess adminAccess;
    private final LocalFileStorageService fileStorage;

    @Transactional
    public AuthTokenResponse signUp(SignUpRequest request) {
        String email = normalizeEmail(request.email());
        if (userRepository.existsByEmail(email)) {
            throw new InvalidRequestException("이미 가입된 이메일입니다.");
        }
        Nickname nickname = profileService.claimNickname(request.nickname(), null);
        User user = userRepository.save(
            User.create(email, passwordEncoder.encode(request.password())));

        Profile profile = profileRepository.save(Profile.create(
            user.getId(), email, nickname, request.state(), request.city(),
            "", null));

        return issueTokens(user, profile);
    }

    @Transactional(readOnly = true)
    public AuthTokenResponse login(LoginRequest request) {
        String email = normalizeEmail(request.email());
        User user = userRepository.findByEmail(email)
            .orElseThrow(() -> new UnauthorizedException("이메일 또는 비밀번호가 올바르지 않습니다."));
        if (!user.hasPassword() || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new UnauthorizedException("이메일 또는 비밀번호가 올바르지 않습니다.");
        }
        Profile profile = profileRepository.findById(user.getId()).orElse(null);
        return issueTokens(user, profile);
    }

    /**
     * 구글·카카오 계정으로 로그인한다. 사용자는 이 순서로 정한다.
     * (1) 이미 연결된 계정의 사용자, (2) 제공자가 검증한 이메일과 같은 이메일의 사용자(이때 계정을 연결한다),
     * (3) 둘 다 없으면 비밀번호 없는 새 사용자. 새 사용자의 닉네임·지역은 비어 있고, 가입 뒤 프로필 API 로 채운다.
     *
     * @param verifiedEmail 제공자가 검증했다고 알려 준 이메일. 검증되지 않았거나 없으면 null
     */
    @Transactional
    public OAuthLoginResponse loginWithProvider(String provider, String providerUserId, String verifiedEmail) {
        UserIdentity.Key key = new UserIdentity.Key(provider, providerUserId);
        User linked = identityRepository.findById(key)
            .flatMap(identity -> userRepository.findById(identity.getUserId()))
            .orElse(null);
        if (linked != null) {
            return new OAuthLoginResponse(issueTokens(linked), false);
        }

        String email = verifiedEmail == null ? null : normalizeEmail(verifiedEmail);
        User existing = email == null ? null : userRepository.findByEmail(email).orElse(null);
        boolean isNewUser = existing == null;
        User user = isNewUser ? userRepository.save(User.createWithoutPassword(email)) : existing;
        if (isNewUser) {
            profileRepository.save(Profile.create(user.getId(), email, null, null, null, "", null));
        }
        if (!isNewUser) {
            if (user.hasPassword()) {
                // 가입할 때 이메일 소유를 확인하지 않으므로 이 비밀번호는 남이 먼저 만들어 둔 것일 수 있다.
                // 제공자가 이메일 주인을 확인했으니 비밀번호와 기존 토큰을 버린다. 주인은 재설정으로 다시 만들 수 있다.
                user.clearPassword();
                user.invalidateTokens();
            }
            user.markEmailVerified();
            userRepository.save(user);
        }
        identityRepository.save(new UserIdentity(key, user.getId()));
        return new OAuthLoginResponse(issueTokens(user), isNewUser);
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
    public AuthUser getMe(Viewer viewer) {
        String userId = viewer.requireUserId();
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));
        Profile profile = profileRepository.findById(userId).orElse(null);
        return AuthUser.of(user, profile, viewer.admin());
    }

    /**
     * 회원 탈퇴: 계정과 그 사용자의 흔적을 지운다. 글과 댓글은 "탈퇴한 사용자"의 것으로 남는다.
     * 파일은 DB 정리 뒤 같은 트랜잭션 안에서 지운다. 파일을 못 지우면 DB 도 되돌려 다시 시도할 수 있게 한다.
     */
    @Transactional
    public void deleteAccount(String userId) {
        if (userRepository.findById(userId).isEmpty()) {
            throw new ResourceNotFoundException("User", "id", userId);
        }
        accountEraser.erase(userId);
        fileStorage.deleteUserFiles(userId);
    }

    @Transactional
    public void changePassword(String userId, ChangePasswordRequest request) {
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));
        if (!user.hasPassword() || !passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new InvalidRequestException("현재 비밀번호가 올바르지 않습니다.");
        }
        user.changePassword(passwordEncoder.encode(request.newPassword()));
        user.invalidateTokens();
        userRepository.save(user);
    }

    private AuthTokenResponse issueTokens(User user) {
        return issueTokens(user, profileRepository.findById(user.getId()).orElse(null));
    }

    private AuthTokenResponse issueTokens(User user, Profile profile) {
        String accessToken = tokenProvider.createAccessToken(
            user.getId(), user.getEmail(), user.getTokenVersion());
        String refreshToken = tokenProvider.createRefreshToken(
            user.getId(), user.getTokenVersion());
        return AuthTokenResponse.of(accessToken, refreshToken,
            tokenProvider.getAccessExpiresInSeconds(), AuthUser.of(user, profile, adminAccess.isAdmin(user)));
    }

    private String normalizeEmail(String email) {
        if (email == null || email.isBlank()) {
            throw new InvalidRequestException("이메일은 필수입니다.");
        }
        return email.trim().toLowerCase();
    }
}
