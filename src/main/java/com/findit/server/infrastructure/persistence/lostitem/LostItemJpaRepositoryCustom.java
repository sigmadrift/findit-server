package com.findit.server.infrastructure.persistence.lostitem;

import com.findit.server.domain.lostitem.LostItem;
import java.util.List;

/**
 * Custom repository interface for batch upsert operations on {@link LostItem}.
 */
public interface LostItemJpaRepositoryCustom {
    void upsertBatch(String source, List<LostItem> items);
}
