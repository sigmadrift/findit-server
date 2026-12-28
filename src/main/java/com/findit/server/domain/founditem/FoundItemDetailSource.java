package com.findit.server.domain.founditem;

import java.util.Optional;

/** 출처의 상세 API. 상세 API 가 없는 출처이거나 호출이 꺼져 있으면 비어 있다. 호출이 실패하면 예외를 던진다. */
public interface FoundItemDetailSource {

    Optional<FoundItemDetail> fetch(String source, String atcId, String fdSn);
}
