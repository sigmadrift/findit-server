package com.findit.server.application.collection;

import java.util.List;

/** 한 종류의 물품을 저장하는 곳. 출처와 무관하다. */
public interface ItemSink<T> {

    ItemKind kind();

    /**
     * 한 페이지를 한 트랜잭션으로 upsert 하고, 이번에 처음 저장된 물품만 돌려준다.
     * 같은 atc_id 가 다른 출처로 이미 저장돼 있으면 그 행을 건드리지 않는다.
     */
    List<T> save(String source, List<T> items);

    /** 하루치 수집이 끝난 뒤(성공이든 실패든) 그날 처음 저장된 물품으로 할 일. */
    default void afterDay(List<T> newItems) {
    }
}
