package com.findit.server.application.seo;

import com.findit.server.application.seo.FoundItemListing.Item;
import com.findit.server.application.seo.FoundItemListing.Link;
import com.findit.server.application.seo.FoundItemListing.Links;
import com.findit.server.domain.founditem.FoundItem;
import com.findit.server.domain.founditem.FoundItemGroup;
import com.findit.server.domain.founditem.FoundItemRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 보관 장소별·분류별 습득물 목록. 건수 집계는 전체 행을 훑으므로 한 시간에 한 번만 하고
 * 페이지와 sitemap 이 그 결과를 함께 쓴다. 최근 습득물은 요청마다 인덱스로 읽는다.
 */
@Service
@RequiredArgsConstructor
public class FoundItemListingService {

    private static final Duration CATALOG_TTL = Duration.ofHours(1);
    private static final int NEWEST_COUNT = 30;
    private static final int NEIGHBORS_EACH_SIDE = 5;
    /** 장소 페이지는 이름이 적히는 분류를 빼고 보여 주므로, 빼고도 채워지게 넉넉히 읽는다. */
    private static final int PLACE_READ_COUNT = NEWEST_COUNT * 4;

    private final FoundItemRepository foundItemRepository;
    private final Clock clock;

    private FoundItemCatalog catalog;
    private Instant catalogExpiresAt;

    /** sitemap 에 싣는 목록 페이지 하나. */
    public record IndexedPage(String path, LocalDate latest) {
    }

    /** 습득물이 하나도 없는 장소면 빈 값. */
    public Optional<FoundItemListing> place(String name) {
        FoundItemCatalog current = catalog();
        return current.place(name).flatMap(group -> listing(group, SitePath.place(name),
            foundItemRepository.findNewestByPlace(name, PLACE_READ_COUNT).stream()
                .filter(item -> !FoundItemCatalog.carriesNames(item.getPrdtClNm())).limit(NEWEST_COUNT).toList(),
            links("이름이 비슷한 보관 장소", current.indexedNeighborsOf(name, NEIGHBORS_EACH_SIDE).stream(), SitePath::place),
            links("종류별 습득물", current.indexedMajors(), SitePath::category)));
    }

    /** {@code name} 은 대분류("지갑")나 저장된 분류 이름("지갑 > 남성용 지갑")이다. 습득물이 하나도 없으면 빈 값. */
    public Optional<FoundItemListing> category(String name) {
        FoundItemCatalog current = catalog();
        String major = FoundItemCatalog.majorOf(name);
        return current.category(name).flatMap(group -> listing(group, SitePath.category(name),
            foundItemRepository.findNewestByCategories(current.storedCategoriesIn(name), NEWEST_COUNT),
            links(major + " 세부 분류", without(name, current.indexedSubcategoriesOf(major)), SitePath::category),
            links("종류별 습득물", without(name, current.indexedMajors()), SitePath::category)));
    }

    public List<IndexedPage> indexedPages() {
        FoundItemCatalog current = catalog();
        return Stream.concat(
            current.indexedCategories().map(group -> new IndexedPage(SitePath.category(group.name()), group.latest())),
            current.indexedPlaces().map(group -> new IndexedPage(SitePath.place(group.name()), group.latest()))
        ).toList();
    }

    /** 집계한 뒤에 모두 지워졌으면 빈 값이다. */
    private static Optional<FoundItemListing> listing(FoundItemGroup group, String path, List<FoundItem> newest,
                                                      Links... related) {
        if (newest.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new FoundItemListing(group.name(), path, group.count(), group.latest(),
            FoundItemCatalog.isIndexed(group), newest.stream().map(Item::of).toList(), List.of(related)));
    }

    private static Links links(String title, Stream<FoundItemGroup> groups, Function<String, String> path) {
        return new Links(title, groups.map(group -> new Link(group.name(), path.apply(group.name()))).toList());
    }

    private static Stream<FoundItemGroup> without(String name, Stream<FoundItemGroup> groups) {
        return groups.filter(group -> !group.name().equals(name));
    }

    private synchronized FoundItemCatalog catalog() {
        Instant now = clock.instant();
        if (catalog == null || !now.isBefore(catalogExpiresAt)) {
            List<FoundItemGroup> byCategory = foundItemRepository.groupByCategory();
            List<String> named = byCategory.stream().map(FoundItemGroup::name).filter(FoundItemCatalog::carriesNames).toList();
            catalog = new FoundItemCatalog(foundItemRepository.groupByPlaceExcluding(named), byCategory);
            catalogExpiresAt = now.plus(CATALOG_TTL);
        }
        return catalog;
    }
}
