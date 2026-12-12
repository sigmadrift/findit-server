package com.findit.server.application.collection;

import com.findit.server.application.notification.NotificationApplicationService;
import com.findit.server.domain.founditem.FoundItem;
import com.findit.server.domain.founditem.FoundItemRepository;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class FoundItemSink implements ItemSink<FoundItem> {

    private static final Logger log = LoggerFactory.getLogger(FoundItemSink.class);

    private final FoundItemRepository repository;
    private final NotificationApplicationService notificationService;

    public FoundItemSink(FoundItemRepository repository, NotificationApplicationService notificationService) {
        this.repository = repository;
        this.notificationService = notificationService;
    }

    @Override
    public ItemKind kind() {
        return ItemKind.FOUND;
    }

    @Override
    @Transactional
    public List<FoundItem> save(String source, List<FoundItem> items) {
        Map<String, FoundItem> byId = new LinkedHashMap<>();
        items.forEach(item -> byId.put(item.getAtcId(), item));
        // upsert 는 기존 행도 갱신하므로, 처음 들어온 항목은 upsert 전에 있던 atc_id 로 가린다.
        Set<String> existing = new HashSet<>(repository.findExistingAtcIds(byId.keySet()));
        repository.upsertBatch(source, List.copyOf(byId.values()));
        return byId.values().stream().filter(item -> !existing.contains(item.getAtcId())).toList();
    }

    @Override
    @Transactional
    public int removeGone(String source, List<String> atcIds) {
        return repository.deleteBySource(source, atcIds);
    }

    /** 새 습득물을 사용자 키워드와 매칭해 알림을 만든다. */
    @Override
    public void afterDay(List<FoundItem> newItems) {
        int created = notificationService.generateForNewFoundItems(newItems);
        log.info("[수집] 신규 습득물 {}건으로 키워드 알림 {}건 생성", newItems.size(), created);
    }
}
