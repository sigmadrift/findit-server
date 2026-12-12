package com.findit.server.application.lostitem;

import com.findit.server.application.lostitem.dto.LostItemDto;
import com.findit.server.domain.lostitem.LostItem;
import com.findit.server.domain.lostitem.LostItemRepository;
import com.findit.server.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class LostItemApplicationService {

    private final LostItemRepository lostItemRepository;

    @Transactional(readOnly = true)
    public Page<LostItemDto> getAllLostItems(int page, int size) {
        Pageable pageable = pageOf(page, size, Sort.by(Sort.Direction.DESC, "lstYmd", "atcId"));
        return lostItemRepository.findAll(pageable)
            .map(LostItemDto::fromEntity);
    }

    @Transactional(readOnly = true)
    public LostItemDto getLostItemByAtcId(String atcId) {
        LostItem lostItem = lostItemRepository.findByAtcId(atcId)
            .orElseThrow(() -> new ResourceNotFoundException("LostItem", "atcId", atcId));
        return LostItemDto.fromEntity(lostItem);
    }

    @Transactional(readOnly = true)
    public Page<LostItemDto> searchByKeyword(String keyword, int page, int size) {
        Pageable pageable = pageOf(page, size);
        return lostItemRepository.searchByKeyword(keyword, pageable)
            .map(LostItemDto::fromEntity);
    }

    private Pageable pageOf(int page, int size) {
        return PageRequest.of(page, size);
    }

    private Pageable pageOf(int page, int size, Sort sort) {
        return PageRequest.of(page, size, sort);
    }
}
