package com.findit.server.domain.founditem;

import java.time.Instant;
import java.util.Optional;

/** 저장해 둔 습득물 상세 정보. */
public interface FoundItemDetailStore {

    /** @param fetchedAt 상세 API 에서 마지막으로 받은 시각. 받은 적이 없으면 null */
    record Stored(String source, String fdSn, FoundItemDetail detail, Instant fetchedAt) {
    }

    Optional<Stored> find(String atcId);

    void save(String atcId, FoundItemDetail detail, Instant fetchedAt);
}
