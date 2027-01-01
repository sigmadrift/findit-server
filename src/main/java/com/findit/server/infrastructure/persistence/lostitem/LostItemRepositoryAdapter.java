package com.findit.server.infrastructure.persistence.lostitem;

import com.findit.server.domain.lostitem.LostItem;
import com.findit.server.domain.lostitem.LostItemRepository;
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
public class LostItemRepositoryAdapter implements LostItemRepository {

    private final LostItemJpaRepository lostItemJpaRepository;

    @Override
    public List<LostItem> findAll(Sort sort) {
        return lostItemJpaRepository.findAll(sort);
    }

    @Override
    public Page<LostItem> findAll(Pageable pageable) {
        return lostItemJpaRepository.findAll(pageable);
    }

    @Override
    public Optional<LostItem> findByAtcId(String atcId) {
        return lostItemJpaRepository.findByAtcId(atcId);
    }

    @Override
    public boolean existsByAtcId(String atcId) {
        return lostItemJpaRepository.existsByAtcId(atcId);
    }

    @Override
    public List<LostItem> findByPrdtClNm(String prdtClNm) {
        return lostItemJpaRepository.findByPrdtClNm(prdtClNm);
    }

    @Override
    public Page<LostItem> search(ItemSearch search, Pageable pageable) {
        return lostItemJpaRepository.findAll(ItemSearchSpecification.<LostItem>of(search, "lstYmd", "lstPlace"), pageable);
    }

    @Override
    public List<LostItem> findRecentLostItemsByType(String itemType, String startYmd) {
        return lostItemJpaRepository.findRecentLostItemsByType(itemType, startYmd);
    }

    @Override
    public void upsertBatch(String source, List<LostItem> items) {
        lostItemJpaRepository.upsertBatch(source, items);
    }

    @Override
    public List<String> findExistingAtcIds(Collection<String> atcIds) {
        if (atcIds.isEmpty()) {
            return List.of();
        }
        return lostItemJpaRepository.findExistingAtcIds(atcIds);
    }
}
