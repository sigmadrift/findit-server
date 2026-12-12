package com.findit.server.application.collection;

import com.findit.server.domain.lostitem.LostItem;
import com.findit.server.domain.lostitem.LostItemRepository;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class LostItemSink implements ItemSink<LostItem> {

    private final LostItemRepository repository;

    public LostItemSink(LostItemRepository repository) {
        this.repository = repository;
    }

    @Override
    public ItemKind kind() {
        return ItemKind.LOST;
    }

    @Override
    @Transactional
    public List<LostItem> save(String source, List<LostItem> items) {
        Map<String, LostItem> byId = new LinkedHashMap<>();
        items.forEach(item -> byId.put(item.getAtcId(), item));
        Set<String> existing = new HashSet<>(repository.findExistingAtcIds(byId.keySet()));
        repository.upsertBatch(source, List.copyOf(byId.values()));
        return byId.values().stream().filter(item -> !existing.contains(item.getAtcId())).toList();
    }
}
