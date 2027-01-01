package com.findit.server.application.seo;

import com.findit.server.domain.founditem.FoundItemGroup;
import java.util.ArrayList;
import java.util.List;
import java.util.NavigableMap;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;

/**
 * 한 시점의 보관 장소와 분류 전부. 이름순으로 들고 있다.
 * 분류는 저장된 이름("지갑 > 남성용 지갑")마다 하나, 대분류("지갑")마다 하나다.
 */
final class FoundItemCatalog {

    /** 이보다 적으면 검색 결과에 낼 만한 내용이 없다고 보고 색인에서 뺀다. */
    static final long MIN_INDEXED_COUNT = 20;

    /**
     * 물품명에 사람 이름이 적히는 분류. 이 물건들은 검색엔진이 읽는 페이지에 싣지 않는다.
     * 분류 페이지를 만들지 않고, 장소 페이지의 목록에서도 뺀다.
     */
    private static final Set<String> NAMED_MAJORS = Set.of("카드", "증명서");

    private final NavigableMap<String, FoundItemGroup> places = new TreeMap<>();
    private final NavigableMap<String, FoundItemGroup> categories = new TreeMap<>();
    private final List<String> storedCategories;

    FoundItemCatalog(List<FoundItemGroup> byPlace, List<FoundItemGroup> byStoredCategory) {
        byPlace.forEach(group -> places.put(group.name(), group));
        List<FoundItemGroup> listed = byStoredCategory.stream().filter(group -> !carriesNames(group.name())).toList();
        for (FoundItemGroup group : listed) {
            String major = majorOf(group.name());
            categories.merge(major, group.named(major), FoundItemGroup::plus);
            if (!isMajor(group.name())) {
                categories.put(group.name(), group);
            }
        }
        storedCategories = listed.stream().map(FoundItemGroup::name).toList();
    }

    Optional<FoundItemGroup> place(String name) {
        return Optional.ofNullable(places.get(name));
    }

    Optional<FoundItemGroup> category(String name) {
        return Optional.ofNullable(categories.get(name));
    }

    /** 분류 페이지에 담기는 저장된 분류 이름들. 대분류면 그 아래 전부다. */
    List<String> storedCategoriesIn(String name) {
        return isMajor(name)
            ? storedCategories.stream().filter(stored -> majorOf(stored).equals(name)).toList()
            : List.of(name);
    }

    Stream<FoundItemGroup> indexedPlaces() {
        return indexed(places);
    }

    Stream<FoundItemGroup> indexedCategories() {
        return indexed(categories);
    }

    Stream<FoundItemGroup> indexedMajors() {
        return indexedCategories().filter(group -> isMajor(group.name()));
    }

    Stream<FoundItemGroup> indexedSubcategoriesOf(String major) {
        return indexedCategories().filter(group -> !isMajor(group.name()) && majorOf(group.name()).equals(major));
    }

    /** 이름순으로 바로 앞과 뒤의 색인 대상 장소. 장소 이름은 지역으로 시작해서 대개 가까운 곳이다. */
    List<FoundItemGroup> indexedNeighborsOf(String place, int eachSide) {
        List<FoundItemGroup> neighbors = new ArrayList<>(
            indexed(places.headMap(place, false).descendingMap()).limit(eachSide).toList().reversed());
        indexed(places.tailMap(place, false)).limit(eachSide).forEach(neighbors::add);
        return neighbors;
    }

    static boolean carriesNames(String category) {
        return NAMED_MAJORS.contains(majorOf(category));
    }

    static boolean isIndexed(FoundItemGroup group) {
        return group.count() >= MIN_INDEXED_COUNT && SitePath.canCarry(group.name());
    }

    /** 검색 API 의 category 인자와 같은 규칙이다. " >" 앞이 대분류다. */
    static String majorOf(String category) {
        int separator = category.indexOf(" >");
        return separator < 0 ? category : category.substring(0, separator);
    }

    private static boolean isMajor(String category) {
        return majorOf(category).equals(category);
    }

    private static Stream<FoundItemGroup> indexed(NavigableMap<String, FoundItemGroup> groups) {
        return groups.values().stream().filter(FoundItemCatalog::isIndexed);
    }
}
