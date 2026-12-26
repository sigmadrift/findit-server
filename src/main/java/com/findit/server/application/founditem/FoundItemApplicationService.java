package com.findit.server.application.founditem;

import com.findit.server.application.founditem.dto.FoundItemDto;
import com.findit.server.domain.founditem.FoundItem;
import com.findit.server.domain.founditem.FoundItemRepository;
import com.findit.server.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import com.findit.server.domain.search.ItemSearch;
import org.springframework.data.domain.Page;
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

    private final FoundItemRepository foundItemRepository;

    @Transactional(readOnly = true)
    public Page<FoundItemDto> getAllFoundItems(int page, int size) {
        return foundItemRepository.findAll(newestFirst(page, size))
            .map(FoundItemDto::fromEntity);
    }

    @Transactional(readOnly = true)
    public FoundItemDto getFoundItemByAtcId(String atcId) {
        FoundItem foundItem = foundItemRepository.findByAtcId(atcId)
            .orElseThrow(() -> new ResourceNotFoundException("FoundItem", "atcId", atcId));
        return FoundItemDto.fromEntity(foundItem);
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
