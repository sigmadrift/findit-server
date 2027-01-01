package com.findit.server.application.seo;

import com.findit.server.domain.founditem.FoundItem;
import java.time.LocalDate;
import java.util.List;

/**
 * 보관 장소 하나나 분류 하나의 습득물 목록 페이지에 들어갈 내용. 경로는 모두 인코딩돼 있다.
 *
 * @param indexed 검색 결과에 내도 되는 페이지인지
 */
public record FoundItemListing(String name, String path, long count, LocalDate latest, boolean indexed,
                               List<Item> newest, List<Links> related) {

    /** 공개 페이지에 내는 항목은 이것뿐이다. 내용 글과 연락처는 담지 않는다. */
    public record Item(String name, String path, String category, String place, LocalDate foundDate) {

        static Item of(FoundItem item) {
            return new Item(item.getFdPrdtNm(), SitePath.foundItem(item.getAtcId()), item.getPrdtClNm(),
                item.getDepPlace(), item.getFoundDateValue().toLocalDate());
        }
    }

    public record Links(String title, List<Link> links) {
    }

    public record Link(String label, String path) {
    }
}
