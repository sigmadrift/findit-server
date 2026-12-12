package com.findit.server.config;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.flywaydb.core.api.MigrationState;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.test.context.ActiveProfiles;

import java.io.IOException;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;

// 컨텍스트가 뜨면 ddl-auto=validate로 엔티티와 Flyway 스키마가 일치함이 확인된다.
@DataJpaTest
@ActiveProfiles("test")
class FlywayMigrationTest {

    @Autowired
    private Flyway flyway;

    @Test
    void 모든_마이그레이션이_성공으로_적용된다() throws IOException {
        int scriptCount = new PathMatchingResourcePatternResolver()
            .getResources("classpath:db/migration/V*.sql").length;

        MigrationInfo[] all = flyway.info().all();

        assertEquals(scriptCount, flyway.info().applied().length);
        assertEquals(scriptCount, all.length);
        assertEquals(0, Arrays.stream(all).filter(m -> m.getState() != MigrationState.SUCCESS).count());
    }
}
