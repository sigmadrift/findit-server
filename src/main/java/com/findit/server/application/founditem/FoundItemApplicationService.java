package com.findit.server.application.founditem;

import com.findit.server.application.founditem.dto.FoundItemDto;
import com.findit.server.domain.founditem.FoundItem;
import com.findit.server.domain.founditem.FoundItemRepository;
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
public class FoundItemApplicationService {

    private final FoundItemRepository foundItemRepository;

    @Transactional(readOnly = true)
    public Page<FoundItemDto> getAllFoundItems(int page, int size) {
        Pageable pageable = pageOf(page, size, Sort.by(Sort.Direction.DESC, "fdYmd", "atcId"));
        return foundItemRepository.findAll(pageable)
            .map(FoundItemDto::fromEntity);
    }

    @Transactional(readOnly = true)
    public FoundItemDto getFoundItemByAtcId(String atcId) {
        FoundItem foundItem = foundItemRepository.findByAtcId(atcId)
            .orElseThrow(() -> new ResourceNotFoundException("FoundItem", "atcId", atcId));
        return FoundItemDto.fromEntity(foundItem);
    }

    @Transactional(readOnly = true)
    public Page<FoundItemDto> searchByKeyword(String keyword, int page, int size) {
        Pageable pageable = pageOf(page, size);
        return foundItemRepository.searchByKeyword(keyword, pageable)
            .map(FoundItemDto::fromEntity);
    }

    private Pageable pageOf(int page, int size) {
        return PageRequest.of(page, size);
    }

    private Pageable pageOf(int page, int size, Sort sort) {
        return PageRequest.of(page, size, sort);
    }
}
