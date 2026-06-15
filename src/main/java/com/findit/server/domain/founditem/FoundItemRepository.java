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

    FoundItem save(FoundItem foundItem);

    void deleteByAtcId(String atcId);

    boolean existsByAtcId(String atcId);

    List<FoundItem> findByPrdtClNm(String prdtClNm);

    Page<FoundItem> findByPrdtClNm(String prdtClNm, Pageable pageable);

    Page<FoundItem> findByFdYmdBetween(String start, String end, Pageable pageable);

    List<FoundItem> searchByKeyword(String keyword);

    Page<FoundItem> searchByKeyword(String keyword, Pageable pageable);

    void upsertBatch(List<FoundItem> items);

    /** 주어진 atc_id 들 중 이미 저장돼 있는 것만 반환한다(신규 판별용). */
    List<String> findExistingAtcIds(Collection<String> atcIds);

    List<FoundItem> findRecentFoundItemsByType(String itemType, String startDate);

    Page<FoundItem> findRecentFoundItemsByType(String itemType, String startDate, Pageable pageable);
}
