package com.findit.server.config;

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

/** 행이 있는 V10 DB 에 V11 을 올린다. 운영 DB 와 같은 순서를 별도 스키마에서 재현한다. */
@DataJpaTest
@ActiveProfiles("test")
@Transactional(propagation = Propagation.NOT_SUPPORTED) // Flyway 가 다른 연결로 DDL 을 돌리므로 테스트 트랜잭션을 쓰지 않는다
class FlywayV11MigrationTest {

    private static final String SCHEMA = "v11_upgrade";

    @Autowired
    DataSource dataSource;

    @Test
    void V10_행도_V11_이후_행도_검색_열로_찾힌다() {
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        jdbc.execute("DROP SCHEMA IF EXISTS " + SCHEMA + " CASCADE");
        Flyway.configure().dataSource(dataSource).schemas(SCHEMA).locations("classpath:db/migration")
            .target("10").load().migrate();
        jdbc.update("INSERT INTO " + SCHEMA + ".found_items (atc_id, fd_prdt_nm, prdt_cl_nm, fd_ymd, dep_place, fd_sbjt) "
            + "VALUES ('F2026080100001', 'AirPods 케이스', '전자기기 > 무선이어폰', '20260801', '시흥경찰서', NULL)");
        jdbc.update("INSERT INTO " + SCHEMA + ".lost_items (atc_id, prdt_cl_nm, lst_place, lst_ymd, lst_prdt_nm, lst_sbjt) "
            + "VALUES ('L2026080100001', '지갑 > 여성용 지갑', '강남역', '20260801', '마뗑킴 지갑', '검정색 지갑을 분실하였습니다.')");

        Flyway.configure().dataSource(dataSource).schemas(SCHEMA).locations("classpath:db/migration").load().migrate();

        jdbc.update("INSERT INTO " + SCHEMA + ".found_items (atc_id, fd_prdt_nm, prdt_cl_nm, fd_ymd, dep_place, fd_sbjt, source) "
            + "VALUES ('F2026121300001', '우산', '우산 > 장우산', '20261213', '대전역', '우산(검정색)을 습득하여 보관하고 있습니다.', 'police-portal')");
        String foundSql = "SELECT atc_id FROM " + SCHEMA + ".found_items WHERE search_text LIKE ? ORDER BY atc_id";
        String lostSql = "SELECT atc_id FROM " + SCHEMA + ".lost_items WHERE search_text LIKE ?";

        assertThat(jdbc.queryForList(foundSql, String.class, "%airpods%")).containsExactly("F2026080100001");
        assertThat(jdbc.queryForList(foundSql, String.class, "%시흥경찰서%")).containsExactly("F2026080100001");
        assertThat(jdbc.queryForList(foundSql, String.class, "%검정색%")).containsExactly("F2026121300001");
        assertThat(jdbc.queryForList(lostSql, String.class, "%마뗑킴%")).containsExactly("L2026080100001");
        assertThat(jdbc.queryForList(lostSql, String.class, "%분실하였습니다%")).containsExactly("L2026080100001");
        // 컬럼 경계(줄바꿈)를 넘는 검색어는 맞지 않는다.
        assertThat(jdbc.queryForList(foundSql, String.class, "%케이스 시흥%")).isEmpty();
        jdbc.execute("DROP SCHEMA " + SCHEMA + " CASCADE");
    }
}
