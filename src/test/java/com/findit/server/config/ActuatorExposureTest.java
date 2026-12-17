package com.findit.server.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/**
 * 밖에서는 /actuator/health 만 열린다. 테스트용 application.properties 가 운영 설정 파일을 가리므로
 * 운영 파일의 노출 목록을 직접 읽어 넣고, 테스트 공통 설정이 꺼 둔 메트릭 자동 구성도 다시 켠다.
 */
@SpringBootTest(properties = {"security.api.enabled=true", "spring.autoconfigure.exclude="})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ActuatorExposureTest {

    @Autowired
    MockMvc mvc;

    @DynamicPropertySource
    static void productionExposure(DynamicPropertyRegistry registry) throws IOException {
        Properties production = new Properties();
        try (Reader reader = Files.newBufferedReader(Path.of("src/main/resources/application.properties"))) {
            production.load(reader);
        }
        String exposure = production.getProperty("management.endpoints.web.exposure.include");
        registry.add("management.endpoints.web.exposure.include", () -> exposure);
    }

    @Test
    void 배포_상태_확인이_쓰는_health_는_키_없이_열린다() throws Exception {
        // 테스트 환경에는 메일 서버 등이 없어 DOWN(503)일 수 있다. 여기서는 막히지 않고 상태를 답하는지만 본다.
        mvc.perform(get("/actuator/health")).andExpect(jsonPath("$.status").exists());
    }

    @ParameterizedTest
    @ValueSource(strings = {"/actuator/metrics", "/actuator/metrics/jvm.memory.used", "/actuator/prometheus",
        "/actuator/info", "/actuator/env"})
    void health_말고는_밖에서_보이지_않는다(String path) throws Exception {
        int anonymous = mvc.perform(get(path)).andReturn().getResponse().getStatus();
        assertThat(anonymous).as(path).isIn(401, 404);
        // 데이터 API 키가 있어도 노출하지 않았으므로 내용이 없다.
        int withKey = mvc.perform(get(path).header("X-API-KEY", "test-key")).andReturn().getResponse().getStatus();
        assertThat(withKey).as(path + " (API 키)").isNotEqualTo(200);
    }
}
