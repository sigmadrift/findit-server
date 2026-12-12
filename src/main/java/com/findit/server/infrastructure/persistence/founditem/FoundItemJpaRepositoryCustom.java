package com.findit.server.infrastructure.persistence.founditem;

import com.findit.server.domain.founditem.FoundItem;
import java.util.List;

/**
 * Custom repository interface for batch upsert operations on {@link FoundItem}.
 */
public interface FoundItemJpaRepositoryCustom {
    void upsertBatch(String source, List<FoundItem> items);
}
