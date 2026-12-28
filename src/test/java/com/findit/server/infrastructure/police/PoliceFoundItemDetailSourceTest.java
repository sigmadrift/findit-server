package com.findit.server.infrastructure.police;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.findit.server.domain.founditem.FoundItemDetail;
import com.findit.server.infrastructure.openapi.OpenApiCallException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

class PoliceFoundItemDetailSourceTest {

    private static final String BASE = "http://apis.example/1320000";

    private final RestTemplate restTemplate = new RestTemplate();
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(restTemplate).build();

    private PoliceFoundItemDetailSource source(String key, boolean enabled) {
        return new PoliceFoundItemDetailSource(restTemplate, key, BASE, enabled);
    }

    private static String fixture(String name) throws IOException {
        return new ClassPathResource("police/" + name).getContentAsString(StandardCharsets.UTF_8);
    }

    @Test
    void 경찰관서_습득물은_상세_경로를_불러_전화번호와_보관_상태를_읽는다() throws IOException {
        server.expect(requestTo(allOf(
                containsString("/LosfundInfoInqireService/getLosfundDetailInfo?"),
                containsString("ATC_ID=F2026121300009001"), containsString("FD_SN=2"))))
            .andRespond(withSuccess(fixture("found-detail.xml"), MediaType.APPLICATION_XML));

        FoundItemDetail detail = source("key", true).fetch("police", "F2026121300009001", "2").orElseThrow();

        assertThat(detail.tel()).isEqualTo("02-000-0000");
        assertThat(detail.orgNm()).isEqualTo("시험경찰서");
        assertThat(detail.fdPlace()).isEqualTo("유원지");
        assertThat(detail.fdHor()).isEqualTo("23");
        assertThat(detail.csteSteNm()).isEqualTo("보관중");
        assertThat(detail.keepOrgnSeNm()).isEqualTo("경리계보관");
        assertThat(detail.uniq()).startsWith("내용\n\n 시험경찰서에서는").endsWith("특이사항 : 없음").doesNotContain("\r");
        server.verify();
    }

    @Test
    void 포털기관_습득물은_포털_경로를_부르고_빈_값은_없는_것으로_본다() throws IOException {
        server.expect(requestTo(containsString("/LosPtfundInfoInqireService/getPtLosfundDetailInfo?")))
            .andRespond(withSuccess(fixture("found-detail-portal-empty-fields.xml"), MediaType.APPLICATION_XML));

        FoundItemDetail detail = source("key", true).fetch("police-portal", "V0000000L12130001", "1").orElseThrow();

        assertThat(detail.tel()).isEqualTo("02-000-0001");
        assertThat(detail.keepOrgnSeNm()).isNull();
        assertThat(detail.uniq()).isNull();
        server.verify();
    }

    @Test
    void 상세_API가_없는_출처와_꺼진_상태와_순번이_없는_물품은_부르지_않는다() {
        assertThat(source("key", true).fetch("daejeon-metro", "daejeon-metro:1", "1")).isEmpty();
        assertThat(source("key", true).fetch("police-gg", "F2026121300009001", "1")).isEmpty();
        assertThat(source("key", false).fetch("police", "F2026121300009001", "1")).isEmpty();
        assertThat(source("", true).fetch("police", "F2026121300009001", "1")).isEmpty();
        assertThat(source("key", true).fetch("police", "F2026121300009001", null)).isEmpty();
        server.verify();
    }

    @Test
    void 호출이_실패하면_예외를_던지고_키는_메시지에_없다() {
        server.expect(requestTo(containsString("getLosfundDetailInfo")))
            .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR).body("boom"));

        assertThatThrownBy(() -> source("secret-key", true).fetch("police", "F2026121300009001", "1"))
            .isInstanceOf(OpenApiCallException.class)
            .hasMessageNotContaining("secret-key");
    }
}
