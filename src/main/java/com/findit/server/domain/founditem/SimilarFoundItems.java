package com.findit.server.domain.founditem;

import com.findit.server.domain.search.LostItemClues;
import java.util.List;

/** 분실물과 닮은 습득물. */
public interface SimilarFoundItems {

    /** @param reasons 닮은 까닭. "분류", "색", 그리고 맞은 낱말 순서다 */
    record Match(FoundItem item, List<String> reasons) {
    }

    /** @param total 기준 점수를 넘은 전체 건수. {@code matches} 는 그중 앞의 일부다 */
    record Ranking(long total, List<Match> matches) {
    }

    /** {@code fromYmd}(yyyyMMdd) 이후에 습득한 물건을 닮은 순서로 준다. 점수가 같으면 맞은 낱말이 많은 것, 최근 것 순이다. */
    Ranking rank(LostItemClues clues, String fromYmd, int size);
}
