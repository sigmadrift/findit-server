package com.findit.server.application.auth;

import com.findit.server.application.auth.dto.PasswordResetConfirmRequest;
import com.findit.server.application.auth.dto.PasswordResetRequest;
import com.findit.server.domain.auth.PasswordResetToken;
import com.findit.server.domain.auth.PasswordResetTokenRepository;
import com.findit.server.domain.user.User;
import com.findit.server.domain.user.UserRepository;
import com.findit.server.exception.InvalidRequestException;
import com.findit.server.infrastructure.mail.EmailService;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 비밀번호 재설정: 메일로 원본 토큰을 보내고, DB에는 SHA-256 해시만 저장한다(1회용·30분 만료).
 */
@Service
@RequiredArgsConstructor
public class PasswordResetService {

    private static final Logger log = LoggerFactory.getLogger(PasswordResetService.class);
    private static final long EXPIRY_MINUTES = 30;

    private final UserRepository userRepository;
    private final PasswordResetTokenRepository tokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;

    @Value("${app.frontend.base-url:http://localhost:5173}")
    private String frontendBaseUrl;

    /**
     * 재설정 메일을 발송한다. 가입되지 않은 이메일이어도 사용자 열거 방지를 위해 동일하게 성공 처리한다.
     */
    @Transactional
    public void requestReset(PasswordResetRequest request) {
        String email = request.email().trim().toLowerCase();
        User user = userRepository.findByEmail(email).orElse(null);
        if (user == null) {
            log.info("Password reset requested for non-existent email (ignored): {}", email);
            return;
        }
        String rawToken = UUID.randomUUID().toString().replace("-", "")
            + UUID.randomUUID().toString().replace("-", "");
        tokenRepository.save(PasswordResetToken.create(
            user.getId(), sha256(rawToken), LocalDateTime.now().plusMinutes(EXPIRY_MINUTES)));

        String link = buildResetLink(rawToken);
        emailService.sendPasswordResetEmail(user.getEmail(), link);
    }

    @Transactional
    public void confirmReset(PasswordResetConfirmRequest request) {
        PasswordResetToken token = tokenRepository.findByTokenHash(sha256(request.token()))
            .orElseThrow(() -> new InvalidRequestException("유효하지 않은 재설정 토큰입니다."));
        if (!token.isUsable(LocalDateTime.now())) {
            throw new InvalidRequestException("만료되었거나 이미 사용된 토큰입니다.");
        }
        User user = userRepository.findById(token.getUserId())
            .orElseThrow(() -> new InvalidRequestException("사용자를 찾을 수 없습니다."));
        user.changePassword(passwordEncoder.encode(request.newPassword()));
        user.invalidateTokens();
        userRepository.save(user);
        token.markUsed();
        tokenRepository.save(token);
    }

    private String buildResetLink(String rawToken) {
        String base = frontendBaseUrl.endsWith("/")
            ? frontendBaseUrl.substring(0, frontendBaseUrl.length() - 1)
            : frontendBaseUrl;
        return base + "/reset-password?token=" + rawToken;
    }

    private String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (Exception e) {
            throw new IllegalStateException("토큰 해시 생성 실패", e);
        }
    }
}
