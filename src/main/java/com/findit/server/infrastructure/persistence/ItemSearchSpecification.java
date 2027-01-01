package com.findit.server.infrastructure.persistence;

import com.findit.server.domain.search.ItemSearch;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.jpa.domain.Specification;

/** {@link ItemSearch} 를 습득물·분실물 엔티티의 WHERE 절로 바꾼다. 두 엔티티는 날짜와 장소 필드 이름만 다르다. */
public final class ItemSearchSpecification {

    private ItemSearchSpecification() {
    }

    public static <T> Specification<T> of(ItemSearch search, String ymdField, String placeField) {
        return (root, query, cb) -> {
            List<Predicate> all = new ArrayList<>();
            for (List<String> group : search.termGroups()) {
                all.add(cb.or(group.stream()
                    .map(word -> contains(root, cb, word))
                    .toArray(Predicate[]::new)));
            }
            if (search.category() != null) {
                // 분류는 "지갑 > 남성용 지갑" 꼴이다. 대분류로 고른다.
                all.add(cb.or(
                    cb.equal(root.get("prdtClNm"), search.category()),
                    cb.like(root.get("prdtClNm"), ContainsPattern.escape(search.category()) + " >%", '\\')));
            }
            if (search.place() != null) {
                all.add(cb.equal(root.get(placeField), search.place()));
            }
            if (search.fromYmd() != null) {
                all.add(cb.greaterThanOrEqualTo(root.get(ymdField), search.fromYmd()));
            }
            if (search.toYmd() != null) {
                all.add(cb.lessThanOrEqualTo(root.get(ymdField), search.toYmd()));
            }
            return cb.and(all.toArray(Predicate[]::new));
        };
    }

    private static Predicate contains(Root<?> root, CriteriaBuilder cb, String word) {
        return cb.like(root.get("searchText"), ContainsPattern.of(word), '\\');
    }
}
