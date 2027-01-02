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

/** 사용자와 글이 있는 V15 DB 에 V16 을 올린다. 운영 DB 와 같은 순서를 별도 스키마에서 재현한다. */
@DataJpaTest
@ActiveProfiles("test")
@Transactional(propagation = Propagation.NOT_SUPPORTED) // Flyway 가 다른 연결로 DDL 을 돌리므로 테스트 트랜잭션을 쓰지 않는다
class FlywayV16MigrationTest {

    private static final String SCHEMA = "v16_upgrade";

    @Autowired
    DataSource dataSource;

    @Test
    void 제공자에_연결된_이메일만_확인된_것으로_보고_기존_글과_댓글은_그대로_보인다() {
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        jdbc.execute("DROP SCHEMA IF EXISTS " + SCHEMA + " CASCADE");
        migrate("15");
        String s = SCHEMA + ".";
        jdbc.update("INSERT INTO " + s + "users (id, email, created_at, updated_at) VALUES "
            + "('password-only', 'a@example.com', now(), now()), ('linked', 'b@example.com', now(), now()), "
            + "('no-email', NULL, now(), now())");
        jdbc.update("INSERT INTO " + s + "user_identities (provider, provider_user_id, user_id, created_at) VALUES "
            + "('google', '1', 'linked', now()), ('kakao', '2', 'linked', now()), ('kakao', '3', 'no-email', now())");
        jdbc.update("INSERT INTO " + s + "community (id, title, content, created_at) VALUES ('p', '제목', '내용', now())");
        jdbc.update("INSERT INTO " + s + "community_comment (id, post_id, content, created_at) VALUES ('c', 'p', '댓글', now())");

        migrate("16");

        assertThat(jdbc.queryForList("SELECT id FROM " + s + "users WHERE email_verified_at IS NOT NULL", String.class))
            .containsExactly("linked");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM " + s + "community WHERE hidden_at IS NULL", Integer.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM " + s + "community_comment WHERE hidden_at IS NULL AND NOT secret",
            Integer.class)).isEqualTo(1);
        jdbc.execute("DROP SCHEMA " + SCHEMA + " CASCADE");
    }

    private void migrate(String target) {
        Flyway.configure().dataSource(dataSource).schemas(SCHEMA).locations("classpath:db/migration").target(target)
            .load().migrate();
    }
}
