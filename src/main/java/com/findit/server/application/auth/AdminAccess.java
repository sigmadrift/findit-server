package com.findit.server.application.auth;

import com.findit.server.config.ModerationProperties;
import com.findit.server.domain.user.User;
import com.findit.server.domain.user.UserRepository;
import com.findit.server.domain.user.Viewer;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Service;

/**
 * 누가 관리자인지 정한다. 설정의 관리자 이메일과 같고, 그 이메일의 소유가 확인된 계정만 관리자다.
 * 이메일 가입은 소유를 확인하지 않으므로 이메일이 같다는 것만으로는 관리자가 되지 않는다.
 */
@Service
@RequiredArgsConstructor
@EnableConfigurationProperties(ModerationProperties.class)
public class AdminAccess {

    private final ModerationProperties properties;
    private final UserRepository userRepository;

    public boolean isAdmin(User user) {
        return user.isEmailVerified() && properties.adminEmails().contains(user.getEmail());
    }

    /**
     * 액세스 토큰으로 들어온 사용자. 토큰 버전이 지금과 다르면 관리자로 보지 않는다.
     * 관리자 이메일로 먼저 가입해 둔 사람의 토큰은, 진짜 주인이 계정을 되찾은 뒤에도 만료 전까지 로그인에 쓰이기 때문이다.
     */
    public Viewer viewer(String userId, Integer tokenVersion) {
        boolean admin = tokenVersion != null && !properties.adminEmails().isEmpty()
            && userRepository.findById(userId)
                .filter(user -> user.getTokenVersion() == tokenVersion)
                .filter(this::isAdmin)
                .isPresent();
        return new Viewer(userId, admin);
    }
}
