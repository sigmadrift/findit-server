package com.findit.server.infrastructure.persistence.founditem;

import com.findit.server.domain.founditem.FoundItem;
import com.findit.server.domain.founditem.FoundItemRepository;
import com.findit.server.domain.search.ItemSearch;
import com.findit.server.infrastructure.persistence.ItemSearchSpecification;
import lombok.RequiredArgsConstructor;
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
    public Page<FoundItem> findAll(Pageable pageable) {
        return foundItemJpaRepository.findAll(pageable);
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
        return foundItemJpaRepository.findAll(ItemSearchSpecification.<FoundItem>of(search, "fdYmd"), pageable);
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

}
