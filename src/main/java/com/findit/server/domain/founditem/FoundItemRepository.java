package com.findit.server.domain.founditem;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface FoundItemRepository {

    List<FoundItem> findAll(Sort sort);

    Page<FoundItem> findAll(Pageable pageable);

    Optional<FoundItem> findByAtcId(String atcId);

    boolean existsByAtcId(String atcId);

    List<FoundItem> findByPrdtClNm(String prdtClNm);

    List<FoundItem> searchByKeyword(String keyword);

    Page<FoundItem> searchByKeyword(String keyword, Pageable pageable);

    /** 같은 atc_id 가 다른 출처로 이미 있으면 그 행을 그대로 둔다. first_seen_at 은 처음 저장 때만 정해진다. */
    void upsertBatch(String source, List<FoundItem> items);

    /** 주어진 atc_id 들 중 이미 저장돼 있는 것만 반환한다(신규 판별용). */
    List<String> findExistingAtcIds(Collection<String> atcIds);

    /** {@code source}로 저장된 행 중 주어진 atc_id 를 지우고 지운 건수를 돌려준다. */
    int deleteBySource(String source, Collection<String> atcIds);

    List<FoundItem> findRecentFoundItemsByType(String itemType, String startDate);
}
