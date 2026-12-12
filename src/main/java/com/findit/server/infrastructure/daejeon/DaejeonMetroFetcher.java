package com.findit.server.infrastructure.daejeon;

import com.findit.server.application.collection.DayFetcher;
import com.findit.server.application.collection.DayPage;
import com.findit.server.domain.founditem.FoundDate;
import com.findit.server.domain.founditem.FoundItem;
import com.findit.server.domain.founditem.FoundItemId;
import com.findit.server.domain.shared.ItemCategory;
import com.findit.server.domain.shared.ItemName;
import com.findit.server.domain.shared.LocationName;
import com.findit.server.infrastructure.daejeon.DaejeonLostListResponse.Item;
import com.findit.server.infrastructure.datagokr.DataGoKrClient;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 대전교통공사 도시철도 유실물(getLostList) 수집기. 습득일 하루를 {@code sDate == eDate}로 한 번 부른다.
 * 응답에 페이지가 없으므로 첫 페이지에 그날 전부를 담는다.
 *
 * <p>보관 중인 물건(status 습득, 유실물센터)만 저장하고, 주인에게 인도했거나 폐기·인계한 물건의 ID 는
 * {@link DayPage#goneIds()}로 넘겨 이전에 저장한 행을 지우게 한다.</p>
 */
@Component
public class DaejeonMetroFetcher implements DayFetcher<FoundItem> {

    public static final String SOURCE = "daejeon-metro";
    static final String ID_PREFIX = SOURCE + ":";
    /** 원본에 분류가 없다. 경찰청 데이터의 "대분류 > 중분류" 중 가장 흔한 기타 분류를 쓴다. */
    static final String CATEGORY = "기타물품 > 기타";
    static final String DEP_PLACE = "대전교통공사";

    /** status 값별 보관 중 여부. 표에 없는 값은 보관 중이 아닌 것으로 본다. */
    private static final Map<String, Boolean> KEPT_BY_STATUS = Map.of(
        "습득", true,
        "유실물센터", true,
        "유실자인도", false,
        "자체폐기", false,
        "경찰서인계", false);

    private static final Pattern PAREN_GROUP = Pattern.compile("\\([^()]*\\)");
    private static final Pattern UNCLOSED_PAREN = Pattern.compile("(?s)\\(.*");
    private static final Pattern SPACES = Pattern.compile("\\s+");
    private static final Logger log = LoggerFactory.getLogger(DaejeonMetroFetcher.class);

    private final DataGoKrClient client;
    private final String url;
    private final boolean enabled;

    public DaejeonMetroFetcher(DataGoKrClient client,
                               @Value("${daejeon-metro.api.url:https://apis.data.go.kr/B554695/LostSVC/getLostList}") String url,
                               @Value("${daejeon-metro.api.enabled:true}") boolean enabled) {
        this.client = client;
        this.url = url;
        this.enabled = enabled;
    }

    public boolean isEnabled() {
        return enabled && client.hasKey();
    }

    @Override
    public DayPage<FoundItem> fetchDay(LocalDate ymd, int page, int pageSize) {
        String day = ymd.format(DateTimeFormatter.BASIC_ISO_DATE);
        List<Item> raw = client.get(url, "sDate=" + day + "&eDate=" + day, DaejeonLostListResponse.class).items();

        Map<String, FoundItem> kept = new LinkedHashMap<>();
        Set<String> gone = new LinkedHashSet<>();
        for (Item item : raw) {
            String id = atcId(item);
            Boolean isKept = KEPT_BY_STATUS.get(item.status);
            if (isKept == null) {
                log.warn("[수집] {}: 알 수 없는 status '{}', 보관 중이 아닌 것으로 본다", SOURCE, item.status);
            }
            if (Boolean.TRUE.equals(isKept)) {
                FoundItem found = toFoundItem(id, item);
                if (found != null) {
                    kept.put(id, found);
                }
            } else {
                gone.add(id);
            }
        }
        // 같은 키의 물건이 둘이고 하나만 인도됐으면 남은 하나를 지우지 않는다.
        gone.removeAll(kept.keySet());
        return new DayPage<>(List.copyOf(kept.values()), raw.size(), raw.size(), List.copyOf(gone));
    }

    /**
     * 원본에 ID 가 없어 습득일, 습득 장소, 이름(가리기 전), 등록일로 만든다. status 는 넣지 않는다(바뀌어도 같은 물건이다).
     * 같은 날 같은 곳에서 같은 이름으로 같은 날 등록된 물건 둘은 한 ID 가 된다.
     */
    static String atcId(Item item) {
        String key = String.join("\u001F", nullToEmpty(item.pickupdate), nullToEmpty(item.pickupplace),
            nullToEmpty(item.name), nullToEmpty(item.registerdate));
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(key.getBytes(StandardCharsets.UTF_8));
            return ID_PREFIX + HexFormat.of().formatHex(hash, 0, 8);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** 습득 장소(pickupplace)는 담을 컬럼이 없어 버린다. */
    private static FoundItem toFoundItem(String id, Item item) {
        try {
            return FoundItem.create(
                FoundItemId.of(id),
                ItemName.of(stripParentheses(item.name)),
                ItemCategory.of(CATEGORY),
                FoundDate.of(LocalDate.parse(item.pickupdate.trim())),
                LocationName.of(depPlace(item.keepingplace)),
                stripParentheses(item.comments),
                null,
                null,
                "1");
        } catch (RuntimeException e) {
            // 메시지에 원본 이름을 넣지 않는다(사람 이름이 들어 있을 수 있다).
            log.warn("[수집] {}: 정규화하지 못한 원본을 건너뜀 ({}): {}", SOURCE, id, e.getClass().getSimpleName());
            return null;
        }
    }

    private static String depPlace(String keepingplace) {
        return keepingplace == null || keepingplace.isBlank() ? DEP_PLACE : DEP_PLACE + " " + keepingplace.trim();
    }

    /**
     * 괄호 묶음을 통째로 지운다. 괄호 안에 사람 이름이 여러 꼴로 들어온다(홍길동, 홍*동, 영문 이름, "신분증:홍길동",
     * "보라색, 홍길동"). 꼴로 이름만 골라 내지 못하므로 색상이나 상표 같은 무해한 설명도 함께 지운다.
     * 전각 괄호는 반각으로 보고, 닫히지 않은 괄호는 끝까지 지운다.
     */
    static String stripParentheses(String text) {
        if (text == null) {
            return null;
        }
        String result = text.replace('（', '(').replace('）', ')');
        String previous;
        do {
            previous = result;
            result = PAREN_GROUP.matcher(result).replaceAll(" ");
        } while (!result.equals(previous));
        result = UNCLOSED_PAREN.matcher(result).replaceAll(" ").replace(")", " ");
        return SPACES.matcher(result).replaceAll(" ").trim();
    }

    private static String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}
