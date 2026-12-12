package com.findit.server.infrastructure.police.client;

import com.findit.server.infrastructure.datagokr.DataGoKrClient;
import com.findit.server.infrastructure.police.dto.PoliceApiResponse;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * 경찰청 목록 API(apis.data.go.kr/1320000) 클라이언트. 오퍼레이션 경로와 응답 타입만 다르고 호출 방식은 같다.
 * 호출과 실패 처리는 {@link DataGoKrClient}가 맡는다.
 */
@Service
public class PoliceApiClient {

    private static final Logger logger = LoggerFactory.getLogger(PoliceApiClient.class);

    private final DataGoKrClient client;
    private final String baseUrl;
    private final boolean enabled;

    public PoliceApiClient(DataGoKrClient client,
                           @Value("${police.api.base-url}") String baseUrl,
                           @Value("${police.api.enabled:false}") boolean apiEnabled) {
        this.client = client;
        this.baseUrl = baseUrl;
        this.enabled = apiEnabled && client.hasKey();
        if (!this.enabled) {
            logger.warn("Police API 호출이 비활성화되었습니다. 저장된 데이터만 사용합니다.");
        }
    }

    public boolean isEnabled() {
        return enabled;
    }

    /**
     * 기간·페이지로 목록을 조회한다.
     *
     * @param path         오퍼레이션 경로 (예: /LosPtfundInfoInqireService/getPtLosfundInfoAccToClAreaPd)
     * @param responseType 정상 응답({@code <response>})을 받을 타입
     */
    public <R extends PoliceApiResponse> R fetchList(String path, LocalDate startYmd, LocalDate endYmd,
                                                     int pageNo, int numOfRows, Class<R> responseType) {
        if (!enabled) {
            throw new IllegalStateException("Police API 가 꺼져 있다");
        }
        String query = "START_YMD=" + startYmd.format(DateTimeFormatter.BASIC_ISO_DATE)
            + "&END_YMD=" + endYmd.format(DateTimeFormatter.BASIC_ISO_DATE)
            + "&pageNo=" + pageNo
            + "&numOfRows=" + numOfRows;
        return client.get(baseUrl + path, query, responseType);
    }
}
