package com.findit.server.infrastructure.persistence.founditem;

import com.findit.server.domain.founditem.FoundItem;
import com.findit.server.domain.founditem.FoundItemGroup;
import com.findit.server.domain.founditem.FoundItemRepository;
import com.findit.server.domain.search.ItemSearch;
import com.findit.server.infrastructure.persistence.ItemSearchSpecification;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class FoundItemRepositoryAdapter implements FoundItemRepository {

    private final FoundItemJpaRepository foundItemJpaRepository;

    @Override
    public List<FoundItem> findAll(Sort sort) {
        return foundItemJpaRepository.findAll(sort);
    }

    @Override
    public Optional<FoundItem> findByAtcId(String atcId) {
        return foundItemJpaRepository.findByAtcId(atcId);
    }

    @Override
    public boolean existsByAtcId(String atcId) {
        return foundItemJpaRepository.existsByAtcId(atcId);
    }

    @Override
    public List<FoundItem> findByPrdtClNm(String prdtClNm) {
        return foundItemJpaRepository.findByPrdtClNm(prdtClNm);
    }

    @Override
    public Page<FoundItem> search(ItemSearch search, Pageable pageable) {
        return foundItemJpaRepository.findAll(ItemSearchSpecification.<FoundItem>of(search, "fdYmd", "depPlace"), pageable);
    }

    @Override
    public void upsertBatch(String source, List<FoundItem> items) {
        foundItemJpaRepository.upsertBatch(source, items);
    }

    @Override
    public List<String> findExistingAtcIds(Collection<String> atcIds) {
        if (atcIds.isEmpty()) {
            return List.of();
        }
        return foundItemJpaRepository.findExistingAtcIds(atcIds);
    }

    @Override
    public int deleteBySource(String source, Collection<String> atcIds) {
        if (atcIds.isEmpty()) {
            return 0;
        }
        return foundItemJpaRepository.deleteBySource(source, atcIds);
    }

    @Override
    public List<FoundItem> findRecentFoundItemsByType(String itemType, String startDate) {
        return foundItemJpaRepository.findRecentFoundItemsByType(itemType, startDate);
    }

    @Override
    public List<FoundItemGroup> groupByPlaceExcluding(Collection<String> categories) {
        // 빈 목록의 NOT IN 은 DB 마다 뜻이 달라, 어떤 분류와도 같지 않은 값을 하나 넣는다.
        return foundItemJpaRepository.groupByPlaceExcluding(categories.isEmpty() ? List.of("") : categories);
    }

    @Override
    public List<FoundItemGroup> groupByCategory() {
        return foundItemJpaRepository.groupByCategory();
    }

    @Override
    public List<FoundItem> findNewestByPlace(String place, int limit) {
        return foundItemJpaRepository.findByDepPlaceOrderByFdYmdDescAtcIdDesc(place, Limit.of(limit));
    }

    @Override
    public List<FoundItem> findNewestByCategories(Collection<String> categories, int limit) {
        return foundItemJpaRepository.findByPrdtClNmInOrderByFdYmdDescAtcIdDesc(categories, Limit.of(limit));
    }
}
