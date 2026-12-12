package com.findit.server.domain.lostitem;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface LostItemRepository {

    List<LostItem> findAll(Sort sort);

    Page<LostItem> findAll(Pageable pageable);

    Optional<LostItem> findByAtcId(String atcId);

    boolean existsByAtcId(String atcId);

    List<LostItem> findByPrdtClNm(String prdtClNm);

    List<LostItem> searchByKeyword(String keyword);

    Page<LostItem> searchByKeyword(String keyword, Pageable pageable);

    List<LostItem> findRecentLostItemsByType(String itemType, String startYmd);

    /** 같은 atc_id 가 다른 출처로 이미 있으면 그 행을 그대로 둔다. */
    void upsertBatch(String source, List<LostItem> items);

    /** 주어진 atc_id 들 중 이미 저장돼 있는 것만 반환한다(신규 판별용). */
    List<String> findExistingAtcIds(Collection<String> atcIds);
}
