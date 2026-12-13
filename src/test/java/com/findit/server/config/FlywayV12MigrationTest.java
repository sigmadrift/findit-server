package com.findit.server.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** 사용자가 있는 V11 DB 에 V12 를 올린다. 운영 DB 와 같은 순서를 별도 스키마에서 재현한다. */
@DataJpaTest
@ActiveProfiles("test")
@Transactional(propagation = Propagation.NOT_SUPPORTED) // Flyway 가 다른 연결로 DDL 을 돌리므로 테스트 트랜잭션을 쓰지 않는다
class FlywayV12MigrationTest {

    private static final String SCHEMA = "v12_upgrade";

    @Autowired
    DataSource dataSource;

    @Test
    void 기존_사용자는_그대로이고_비밀번호와_이메일_없는_사용자와_계정_연결을_넣을_수_있다() {
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        jdbc.execute("DROP SCHEMA IF EXISTS " + SCHEMA + " CASCADE");
        Flyway.configure().dataSource(dataSource).schemas(SCHEMA).locations("classpath:db/migration")
            .target("11").load().migrate();
        jdbc.update("INSERT INTO " + SCHEMA + ".users (id, email, password_hash, created_at, updated_at, token_version) "
            + "VALUES ('u-old', 'old@example.com', '$2a$hash', now(), now(), 3)");

        Flyway.configure().dataSource(dataSource).schemas(SCHEMA).locations("classpath:db/migration").load().migrate();

        assertThat(jdbc.queryForMap("SELECT email, password_hash, token_version FROM " + SCHEMA + ".users WHERE id = 'u-old'"))
            .containsEntry("email", "old@example.com")
            .containsEntry("password_hash", "$2a$hash")
            .containsEntry("token_version", 3);
        jdbc.update("INSERT INTO " + SCHEMA + ".users (id, email, password_hash, created_at, updated_at) "
            + "VALUES ('u-new1', NULL, NULL, now(), now()), ('u-new2', NULL, NULL, now(), now())");
        jdbc.update("INSERT INTO " + SCHEMA + ".user_identities (provider, provider_user_id, user_id, created_at) "
            + "VALUES ('google', 'sub-1', 'u-old', now()), ('kakao', '42', 'u-new1', now())");

        assertThatThrownBy(() -> jdbc.update("INSERT INTO " + SCHEMA + ".user_identities "
            + "(provider, provider_user_id, user_id, created_at) VALUES ('google', 'sub-1', 'u-new2', now())"))
            .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update("INSERT INTO " + SCHEMA + ".user_identities "
            + "(provider, provider_user_id, user_id, created_at) VALUES ('kakao', '43', 'nobody', now())"))
            .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update("INSERT INTO " + SCHEMA + ".users (id, email, created_at, updated_at) "
            + "VALUES ('u-dup', 'old@example.com', now(), now())"))
            .isInstanceOf(DataIntegrityViolationException.class);

        jdbc.update("DELETE FROM " + SCHEMA + ".users WHERE id = 'u-old'");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM " + SCHEMA + ".user_identities", Integer.class)).isEqualTo(1);
        jdbc.execute("DROP SCHEMA " + SCHEMA + " CASCADE");
    }
}
