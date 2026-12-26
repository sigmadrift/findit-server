package com.findit.server.application.lostitem;

import com.findit.server.application.lostitem.dto.LostItemDto;
import com.findit.server.domain.lostitem.LostItem;
import com.findit.server.domain.lostitem.LostItemRepository;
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
public class LostItemApplicationService {

    /** 목록과 검색이 함께 쓰는 순서. 분실일 최신순, 같은 날은 atcId 역순. */
    private static final Sort NEWEST_FIRST = Sort.by(Sort.Direction.DESC, "lstYmd", "atcId");

    private final LostItemRepository lostItemRepository;

    @Transactional(readOnly = true)
    public Page<LostItemDto> getAllLostItems(int page, int size) {
        return lostItemRepository.findAll(newestFirst(page, size))
            .map(LostItemDto::fromEntity);
    }

    @Transactional(readOnly = true)
    public LostItemDto getLostItemByAtcId(String atcId) {
        LostItem lostItem = lostItemRepository.findByAtcId(atcId)
            .orElseThrow(() -> new ResourceNotFoundException("LostItem", "atcId", atcId));
        return LostItemDto.fromEntity(lostItem);
    }

    @Transactional(readOnly = true)
    public Page<LostItemDto> search(ItemSearch search, int page, int size) {
        return lostItemRepository.search(search, newestFirst(page, size))
            .map(LostItemDto::fromEntity);
    }

    private static Pageable newestFirst(int page, int size) {
        return PageRequest.of(page, size, NEWEST_FIRST);
    }
}
