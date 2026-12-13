package com.findit.server.infrastructure.police;

import com.findit.server.application.collection.DayFetcher;
import com.findit.server.application.collection.DayPage;
import com.findit.server.domain.founditem.FoundItem;
import com.findit.server.domain.lostitem.LostItem;
import com.findit.server.infrastructure.gyeonggi.GyeonggiOpenApiClient;
import com.findit.server.infrastructure.gyeonggi.GyeonggiPage;
import com.findit.server.infrastructure.police.dto.PoliceApiFoundItem;
import com.findit.server.infrastructure.police.dto.PoliceApiLostItem;
import com.findit.server.infrastructure.police.mapper.FoundItemMapper;
import com.findit.server.infrastructure.police.mapper.LostItemMapper;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * 경찰청 경찰관서 습득물·분실물의 경기도 분량을 경기데이터드림에서 받는 수집기.
 *
 * <p>원본은 경찰청 데이터다. 행을 경찰청 API 의 원본 한 건으로 옮긴 뒤 같은 매퍼로 정규화해, 저장되는 행이
 * {@code police} 출처와 같은 모양이 되게 한다. 물품 ID 는 MANAGE_ID 그대로이고 경찰청 atcId 와 같은 값이다.</p>
 *
 * <p>수집 루프가 주는 페이지 크기 대신 서버 최대치({@value #PAGE_SIZE})로 받는다. 서버는 호출마다 행 순서가 달라
 * 여러 페이지로 나누면 행이 빠지고 겹친다(2026-12-10 습득물 209행을 100행씩 받으면 서로 다른 행이 162개뿐이었다).
 * 하루치는 수백 건이라 한 번에 받는다. 1,000건이 넘는 날은 여전히 나눠 받으므로 빠질 수 있다.</p>
 */
@Component
public class GyeonggiPoliceFetchers {

    public static final String SOURCE = "police-gg";
    static final String FOUND_SERVICE = "AcqustnThngInq";
    static final String LOST_SERVICE = "LsThngInq";
    static final int PAGE_SIZE = 1000;

    private final GyeonggiOpenApiClient client;
    private final FoundItemMapper foundMapper;
    private final LostItemMapper lostMapper;

    public GyeonggiPoliceFetchers(GyeonggiOpenApiClient client, FoundItemMapper foundMapper, LostItemMapper lostMapper) {
        this.client = client;
        this.foundMapper = foundMapper;
        this.lostMapper = lostMapper;
    }

    /** 인증키가 있어야 켜진다. */
    public boolean isEnabled() {
        return client.hasKey();
    }

    /** 취득일자(ACQUSTN_DE) 기준 하루치 습득물. */
    public DayFetcher<FoundItem> found() {
        return (ymd, page, pageSize) -> {
            GyeonggiPage response = client.get(FOUND_SERVICE, "ACQUSTN_DE=" + ymd.format(DateTimeFormatter.BASIC_ISO_DATE), page, PAGE_SIZE);
            return new DayPage<>(
                PoliceDayFetchers.normalize(response.rows(), row -> foundMapper.map(toPoliceFound(row))),
                response.rows().size(), response.totalCount(), List.of());
        };
    }

    /** 분실일자(LS_DE) 기준 하루치 분실물. */
    public DayFetcher<LostItem> lost() {
        return (ymd, page, pageSize) -> {
            GyeonggiPage response = client.get(LOST_SERVICE, "LS_DE=" + ymd.format(DateTimeFormatter.BASIC_ISO_DATE), page, PAGE_SIZE);
            return new DayPage<>(
                PoliceDayFetchers.normalize(response.rows(), row -> lostMapper.map(toPoliceLost(row))),
                response.rows().size(), response.totalCount(), List.of());
        };
    }

    /**
     * ACQUSTN_ID 는 한 습득 건(MANAGE_ID) 안의 물품 순번이라 경찰청 fdSn 과 같은 뜻이다. 사진 URL 이
     * {@code .../getOpenapiAttachFileImage/{MANAGE_ID}/{ACQUSTN_ID}/...} 꼴이고, 경찰청 응답의 사진 URL 도 같은 자리에 fdSn 이 온다.
     * SN_ID 는 조회 결과의 일련번호(1~수천)라 쓰지 않는다.
     */
    static PoliceApiFoundItem toPoliceFound(Map<String, String> row) {
        return PoliceApiFoundItem.builder()
            .atcId(row.get("MANAGE_ID"))
            .fdSn(row.get("ACQUSTN_ID"))
            .fdPrdtNm(row.get("THNG_DTLS"))
            .fdSbjt(row.get("NOTI_CONT"))
            .prdtClNm(row.get("THNG_CLASS_NM"))
            .clrNm(row.get("COLOR_NM"))
            .depPlace(row.get("CUSTODY_PLC"))
            .fdYmd(row.get("ACQUSTN_DE"))
            .fdFilePathImg(row.get("ACQUSTN_THNG_PHOTO_URL"))
            .build();
    }

    /** SN_ID 는 조회 결과의 일련번호라 경찰청 응답의 rnum 자리에 둔다. */
    static PoliceApiLostItem toPoliceLost(Map<String, String> row) {
        return PoliceApiLostItem.builder()
            .lostItemId(row.get("MANAGE_ID"))
            .lostItemName(row.get("LS_THNG_DTLS"))
            .lostItemDescription(row.get("NOTI_CONT"))
            .lostItemCategory(row.get("THNG_CLASS_NM"))
            .lostPlace(row.get("LS_PLC"))
            .lostDate(row.get("LS_DE"))
            .lostItemRnum(row.get("SN_ID"))
            .build();
    }
}
