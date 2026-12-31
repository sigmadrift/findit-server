package com.findit.server.application.founditem;

import com.findit.server.domain.founditem.SimilarFoundItems;
import com.findit.server.domain.lostitem.LostItem;
import com.findit.server.domain.lostitem.LostItemRepository;
import com.findit.server.domain.search.LostItemClues;
import com.findit.server.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class SimilarFoundItemService {

    private final LostItemRepository lostItems;
    private final SimilarFoundItems similarFoundItems;

    @Transactional(readOnly = true)
    public SimilarFoundItems.Ranking findSimilarTo(String lostAtcId, int size) {
        LostItem lost = lostItems.findByAtcId(lostAtcId)
            .orElseThrow(() -> new ResourceNotFoundException("LostItem", "atcId", lostAtcId));
        LostItemClues clues = LostItemClues.of(lost.getLstPrdtNm(), lost.getPrdtClNm(), lost.getLstSbjt());
        return similarFoundItems.rank(clues, lost.getLstYmd(), size);
    }
}
