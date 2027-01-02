package com.findit.server.infrastructure.persistence.user;

import com.findit.server.domain.community.CommunityPost;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * 탈퇴한 사용자의 흔적을 DB 에서 지운다. 사용자 ID 를 담는 표는 모두 여기에 있다.
 * 글과 댓글은 운영 결정에 따라 남기고 작성자와 답을 받는 사람만 끊는다. 신고도 남기고 신고자만 끊는다. 글의 사진 파일은 함께 지우므로 사진 목록도 비운다.
 * 같은 정리를 이미 탈퇴한 사용자에게 한 번 하는 것이 V13 마이그레이션이다.
 */
@Repository
public class AccountEraser {

    private final JdbcTemplate jdbcTemplate;

    public AccountEraser(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void erase(String userId) {
        String withdrawn = CommunityPost.WITHDRAWN_AUTHOR_NICKNAME;
        jdbcTemplate.update("UPDATE community SET author_id = NULL, author_nickname = ?, image_urls = NULL "
            + "WHERE author_id = ?", withdrawn, userId);
        jdbcTemplate.update("UPDATE community_comment SET author_id = NULL, author_nickname = ? "
            + "WHERE author_id = ?", withdrawn, userId);
        jdbcTemplate.update("UPDATE community_comment SET reply_to_author_id = NULL, reply_to_nickname = NULL "
            + "WHERE reply_to_author_id = ?", userId);
        jdbcTemplate.update("UPDATE community_report SET reporter_id = NULL WHERE reporter_id = ?", userId);
        jdbcTemplate.update("DELETE FROM community_like WHERE user_id = ?", userId);
        jdbcTemplate.update("DELETE FROM bookmark WHERE user_id = ?", userId);
        jdbcTemplate.update("DELETE FROM notification WHERE user_id = ?", userId);
        jdbcTemplate.update("DELETE FROM password_reset_tokens WHERE user_id = ?", userId);
        jdbcTemplate.update("DELETE FROM user_identities WHERE user_id = ?", userId);
        jdbcTemplate.update("DELETE FROM profiles WHERE id = ?", userId);
        jdbcTemplate.update("DELETE FROM users WHERE id = ?", userId);
    }
}
