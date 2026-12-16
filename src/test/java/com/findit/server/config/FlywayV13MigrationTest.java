package com.findit.server.config;

import static org.assertj.core.api.Assertions.assertThat;

import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 예전 탈퇴(profiles·users 만 지움)가 남긴 행이 있는 V12 DB 에 V13 을 올린다. 운영 DB 와 같은 순서를 별도 스키마에서 재현한다.
 * 'gone' 은 이미 탈퇴한 사용자, 'kept' 는 남아 있는 사용자다.
 */
@DataJpaTest
@ActiveProfiles("test")
@Transactional(propagation = Propagation.NOT_SUPPORTED) // Flyway 가 다른 연결로 DDL 을 돌리므로 테스트 트랜잭션을 쓰지 않는다
class FlywayV13MigrationTest {

    private static final String SCHEMA = "v13_upgrade";

    @Autowired
    DataSource dataSource;

    @Test
    void 이미_탈퇴한_사용자의_흔적만_정리하고_남은_사용자는_그대로다() {
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        jdbc.execute("DROP SCHEMA IF EXISTS " + SCHEMA + " CASCADE");
        migrate("12");
        String s = SCHEMA + ".";
        jdbc.update("INSERT INTO " + s + "users (id, email, password_hash, created_at, updated_at) "
            + "VALUES ('kept', 'kept@example.com', '$2a$hash', now(), now())");
        jdbc.update("INSERT INTO " + s + "profiles (id, email, nickname, keywords, created_at, updated_at) VALUES "
            + "('kept', 'kept@example.com', '남은이', '', now(), now()), ('gone', 'gone@example.com', '떠난이', '지갑', now(), now())");
        jdbc.update("INSERT INTO " + s + "community (id, title, content, author_id, author_nickname, image_urls, created_at) VALUES "
            + "('p-gone', '제목', '내용', 'gone', '떠난이', '/uploads/community/gone/a.png', now()), "
            + "('p-kept', '제목', '내용', 'kept', '남은이', '/uploads/community/kept/b.png', now()), "
            + "('p-legacy', '제목', '내용', NULL, '옛 작성자', NULL, now())");
        jdbc.update("INSERT INTO " + s + "community_comment (id, post_id, content, author_id, author_nickname, created_at) VALUES "
            + "('c-gone', 'p-kept', '댓글', 'gone', '떠난이', now()), ('c-kept', 'p-gone', '댓글', 'kept', '남은이', now())");
        jdbc.update("INSERT INTO " + s + "community_like (id, user_id, post_id, created_at) VALUES "
            + "('l-gone', 'gone', 'p-kept', now()), ('l-kept', 'kept', 'p-gone', now())");
        jdbc.update("INSERT INTO " + s + "bookmark (id, user_id, item_id, created_at) VALUES "
            + "('b-gone', 'gone', 'item-1', now()), ('b-kept', 'kept', 'item-1', now())");
        jdbc.update("INSERT INTO " + s + "notification (id, user_id, type, title, created_at) VALUES "
            + "('n-gone', 'gone', 'keyword', '지갑', now()), ('n-kept', 'kept', 'keyword', '지갑', now())");
        jdbc.update("INSERT INTO " + s + "password_reset_tokens (id, user_id, token_hash, expires_at, created_at) VALUES "
            + "('t-gone', 'gone', 'h1', now(), now()), ('t-kept', 'kept', 'h2', now(), now())");

        migrate(null);

        assertThat(jdbc.queryForMap("SELECT author_id, author_nickname, image_urls FROM " + s + "community WHERE id = 'p-gone'"))
            .containsEntry("author_id", null)
            .containsEntry("author_nickname", "탈퇴한 사용자")
            .containsEntry("image_urls", null);
        assertThat(jdbc.queryForMap("SELECT author_id, author_nickname, image_urls FROM " + s + "community WHERE id = 'p-kept'"))
            .containsEntry("author_id", "kept")
            .containsEntry("author_nickname", "남은이")
            .containsEntry("image_urls", "/uploads/community/kept/b.png");
        assertThat(jdbc.queryForMap("SELECT author_nickname FROM " + s + "community WHERE id = 'p-legacy'"))
            .containsEntry("author_nickname", "옛 작성자");
        assertThat(jdbc.queryForMap("SELECT author_id, author_nickname FROM " + s + "community_comment WHERE id = 'c-gone'"))
            .containsEntry("author_id", null)
            .containsEntry("author_nickname", "탈퇴한 사용자");
        assertThat(jdbc.queryForMap("SELECT author_id, author_nickname FROM " + s + "community_comment WHERE id = 'c-kept'"))
            .containsEntry("author_id", "kept")
            .containsEntry("author_nickname", "남은이");
        for (String table : new String[] {"community_like", "bookmark", "notification", "password_reset_tokens"}) {
            assertThat(jdbc.queryForList("SELECT user_id FROM " + s + table, String.class)).as(table).containsExactly("kept");
        }
        assertThat(jdbc.queryForList("SELECT id FROM " + s + "profiles", String.class)).containsExactly("kept");
        jdbc.execute("DROP SCHEMA " + SCHEMA + " CASCADE");
    }

    private void migrate(String target) {
        var config = Flyway.configure().dataSource(dataSource).schemas(SCHEMA).locations("classpath:db/migration");
        (target == null ? config : config.target(target)).load().migrate();
    }
}
