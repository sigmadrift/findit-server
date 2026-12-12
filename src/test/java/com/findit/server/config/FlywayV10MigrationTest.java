package com.findit.server.config;

import java.util.Map;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

/** 기존 데이터가 있는 DB(V9)에 V10 을 올린다. 운영 DB 와 같은 순서를 별도 스키마에서 재현한다. */
@DataJpaTest
@ActiveProfiles("test")
@Transactional(propagation = Propagation.NOT_SUPPORTED) // Flyway 가 다른 연결로 DDL 을 돌리므로 테스트 트랜잭션을 쓰지 않는다
class FlywayV10MigrationTest {

    private static final String SCHEMA = "v10_upgrade";

    @Autowired
    DataSource dataSource;

    @Test
    void V9_데이터에_V10을_올리면_기존_행은_police이고_알림_처리됨이다() {
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        jdbc.execute("DROP SCHEMA IF EXISTS " + SCHEMA + " CASCADE");
        Flyway.configure().dataSource(dataSource).schemas(SCHEMA).locations("classpath:db/migration")
            .target("9").load().migrate();
        jdbc.update("INSERT INTO " + SCHEMA + ".found_items (atc_id, fd_prdt_nm, prdt_cl_nm, fd_ymd, dep_place) "
            + "VALUES ('F2026080100001', '지갑', '지갑', '2026-08-01', '경찰서')");
        jdbc.update("INSERT INTO " + SCHEMA + ".lost_items (atc_id, prdt_cl_nm, lst_place, lst_ymd) "
            + "VALUES ('L2026080100001', '지갑', '강남역', '2026-08-01')");

        Flyway.configure().dataSource(dataSource).schemas(SCHEMA).locations("classpath:db/migration").load().migrate();

        Map<String, Object> found = jdbc.queryForMap("SELECT source, first_seen_at, alert_processed_at FROM "
            + SCHEMA + ".found_items WHERE atc_id = 'F2026080100001'");
        assertThat(found.get("source")).isEqualTo("police");
        assertThat(found.get("first_seen_at")).isNotNull();
        assertThat(found.get("alert_processed_at")).isNotNull();
        assertThat(jdbc.queryForObject("SELECT source FROM " + SCHEMA + ".lost_items WHERE atc_id = 'L2026080100001'",
            String.class)).isEqualTo("police");

        // V10 이후 들어오는 행은 알림 미처리(NULL)로 시작하고 first_seen_at 은 저장 시각으로 채워진다.
        jdbc.update("INSERT INTO " + SCHEMA + ".found_items (atc_id, fd_prdt_nm, prdt_cl_nm, fd_ymd, dep_place, source) "
            + "VALUES ('V0007714L12110014', '수모', '스포츠용품', '2026-12-11', '스포츠센터', 'police-portal')");
        Map<String, Object> fresh = jdbc.queryForMap("SELECT first_seen_at, alert_processed_at FROM "
            + SCHEMA + ".found_items WHERE atc_id = 'V0007714L12110014'");
        assertThat(fresh.get("first_seen_at")).isNotNull();
        assertThat(fresh.get("alert_processed_at")).isNull();
        jdbc.execute("DROP SCHEMA " + SCHEMA + " CASCADE");
    }
}
