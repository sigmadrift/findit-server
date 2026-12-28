package com.findit.server.infrastructure.police;

import com.findit.server.domain.founditem.FoundItemDetail;
import com.findit.server.domain.founditem.FoundItemDetailSource;
import com.findit.server.infrastructure.datagokr.DataGoKrClient;
import com.findit.server.infrastructure.police.dto.PoliceApiFoundItem;
import com.findit.server.infrastructure.police.dto.PoliceApiFoundItemResponse;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

/**
 * 경찰청 습득물 상세 조회. 경찰관서 접수분과 포털기관 접수분은 경로만 다르다.
 * 사용자가 상세 화면을 기다리는 동안 부르므로 수집용보다 짧게 끊는 RestTemplate 을 쓴다.
 */
@Component
public class PoliceFoundItemDetailSource implements FoundItemDetailSource {

    private static final Map<String, String> PATH_BY_SOURCE = Map.of(
        "police", "/LosfundInfoInqireService/getLosfundDetailInfo",
        "police-portal", "/LosPtfundInfoInqireService/getPtLosfundDetailInfo");

    private final DataGoKrClient client;
    private final String baseUrl;
    private final boolean enabled;

    public PoliceFoundItemDetailSource(@Qualifier("detailRestTemplate") RestTemplate restTemplate,
                                       @Value("${police.api.service-key:}") String serviceKey,
                                       @Value("${police.api.base-url}") String baseUrl,
                                       @Value("${police.api.enabled:true}") boolean apiEnabled) {
        this.client = new DataGoKrClient(restTemplate, serviceKey);
        this.baseUrl = baseUrl;
        this.enabled = apiEnabled && client.hasKey();
    }

    @Override
    public Optional<FoundItemDetail> fetch(String source, String atcId, String fdSn) {
        String path = PATH_BY_SOURCE.get(source);
        if (!enabled || path == null || fdSn == null || fdSn.isBlank()) {
            return Optional.empty();
        }
        String query = "ATC_ID=" + URLEncoder.encode(atcId, StandardCharsets.UTF_8)
            + "&FD_SN=" + URLEncoder.encode(fdSn, StandardCharsets.UTF_8);
        return client.get(baseUrl + path, query, PoliceApiFoundItemResponse.class)
            .getItems().stream().findFirst().map(PoliceFoundItemDetailSource::toDetail);
    }

    static FoundItemDetail toDetail(PoliceApiFoundItem item) {
        return new FoundItemDetail(clean(item.getTel()), clean(item.getOrgNm()), clean(item.getFdPlace()),
            clean(item.getFdHor()), clean(item.getCsteSteNm()), clean(item.getFndKeepOrgnSeNm()), clean(item.getUniq()));
    }

    /** 원본은 줄바꿈을 CR 로 준다. 빈 값은 없는 것으로 본다. */
    private static String clean(String value) {
        if (value == null) {
            return null;
        }
        String text = value.replace("\r\n", "\n").replace('\r', '\n').strip();
        return text.isEmpty() ? null : text;
    }
}
