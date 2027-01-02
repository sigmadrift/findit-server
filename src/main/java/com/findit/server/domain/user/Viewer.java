package com.findit.server.domain.user;

import com.findit.server.exception.ForbiddenException;
import com.findit.server.exception.UnauthorizedException;

/**
 * 요청을 보낸 사람. 로그인하지 않았으면 userId 가 null 이다.
 * admin 은 토큰이 아니라 요청마다 서버가 판단한 값이다.
 */
public record Viewer(String userId, boolean admin) {

    public static final Viewer GUEST = new Viewer(null, false);

    public String requireUserId() {
        if (userId == null) {
            throw new UnauthorizedException("로그인이 필요합니다.");
        }
        return userId;
    }

    public void requireAdmin() {
        requireUserId();
        if (!admin) {
            throw new ForbiddenException("관리자만 할 수 있습니다.");
        }
    }
}
