package com.findit.server.application.founditem;

import com.findit.server.application.founditem.dto.FoundItemDto;
import com.findit.server.domain.founditem.FoundItem;
import com.findit.server.domain.founditem.FoundItemRepository;
import com.findit.server.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import com.findit.server.domain.search.ItemSearch;
import org.springframework.data.domain.Page;
import com.findit.server.domain.founditem.FoundItemDetail;
import com.findit.server.domain.founditem.FoundItemDetailSource;
import com.findit.server.domain.founditem.FoundItemDetailStore;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class FoundItemApplicationService {

    /** 목록과 검색이 함께 쓰는 순서. 습득일 최신순, 같은 날은 atcId 역순. */
    private static final Sort NEWEST_FIRST = Sort.by(Sort.Direction.DESC, "fdYmd", "atcId");

    private static final Logger log = LoggerFactory.getLogger(FoundItemApplicationService.class);
    private static final Duration DETAIL_TTL = Duration.ofHours(24);

    private final FoundItemRepository foundItemRepository;
    private final FoundItemDetailStore detailStore;
    private final FoundItemDetailSource detailSource;
    private final Clock clock;

    @Transactional(readOnly = true)
    public Page<FoundItemDto> getAllFoundItems(int page, int size) {
        return foundItemRepository.findAll(newestFirst(page, size))
            .map(FoundItemDto::fromEntity);
    }

    /**
     * 물품과 상세 정보. 상세 정보를 받은 적이 없거나 하루가 지났으면 출처에서 다시 받아 저장한다.
     * 보관 상태가 바뀌기 때문에 한 번 받고 끝내지 않는다. 출처 호출이 실패하면 저장된 정보로 답한다.
     * 외부 호출을 기다리는 동안 DB 연결을 잡지 않도록 트랜잭션으로 묶지 않는다.
     */
    public FoundItemDto getFoundItemByAtcId(String atcId) {
        FoundItem foundItem = foundItemRepository.findByAtcId(atcId)
            .orElseThrow(() -> new ResourceNotFoundException("FoundItem", "atcId", atcId));
        FoundItemDetailStore.Stored stored = detailStore.find(atcId)
            .orElseThrow(() -> new ResourceNotFoundException("FoundItem", "atcId", atcId));
        return FoundItemDto.of(foundItem, refreshed(atcId, stored));
    }

    private FoundItemDetail refreshed(String atcId, FoundItemDetailStore.Stored stored) {
        Instant now = clock.instant();
        if (stored.fetchedAt() != null && stored.fetchedAt().isAfter(now.minus(DETAIL_TTL))) {
            return stored.detail();
        }
        try {
            Optional<FoundItemDetail> fetched = detailSource.fetch(stored.source(), atcId, stored.fdSn());
            if (fetched.isPresent()) {
                detailStore.save(atcId, fetched.get(), now);
                return fetched.get();
            }
        } catch (RuntimeException e) {
            log.warn("[상세] 출처에서 받지 못해 저장된 정보로 답함: atcId={} {}", atcId, e.getMessage());
        }
        return stored.detail();
    }

    @Transactional(readOnly = true)
    public Page<FoundItemDto> search(ItemSearch search, int page, int size) {
        return foundItemRepository.search(search, newestFirst(page, size))
            .map(FoundItemDto::fromEntity);
    }

    private static Pageable newestFirst(int page, int size) {
        return PageRequest.of(page, size, NEWEST_FIRST);
    }
}
