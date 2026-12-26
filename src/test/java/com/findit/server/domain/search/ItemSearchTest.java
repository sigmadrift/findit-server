package com.findit.server.domain.search;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class ItemSearchTest {

    @Test
    void 낱말마다_묶음이_되고_동의어가_있으면_묶음에_함께_든다() {
        ItemSearch search = ItemSearch.of("  검정   지갑 ", null, null, null);

        assertThat(search.termGroups()).hasSize(2);
        assertThat(search.termGroups().get(0)).contains("검정", "블랙", "검은");
        assertThat(search.termGroups().get(1)).containsExactly("지갑");
    }

    @Test
    void 대소문자를_가리지_않고_같은_낱말은_한_번만_쓴다() {
        assertThat(ItemSearch.of("iPhone IPHONE 아이폰", null, null, null).termGroups())
            .containsExactly(List.of("아이폰", "iphone"), List.of("아이폰", "iphone"));
        assertThat(ItemSearch.of("우산 우산", null, null, null).termGroups()).containsExactly(List.of("우산"));
    }

    @Test
    void 낱말이_너무_많으면_앞의_것만_쓴다() {
        assertThat(ItemSearch.of("가1 가2 가3 가4 가5 가6 가7 가8", null, null, null).termGroups())
            .hasSize(ItemSearch.MAX_TERMS);
    }

    @Test
    void 날짜는_저장_형식으로_바꾸고_빈_분류는_없는_것으로_본다() {
        ItemSearch search = ItemSearch.of("지갑", "  ", LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31));

        assertThat(search.category()).isNull();
        assertThat(search.fromYmd()).isEqualTo("20261201");
        assertThat(search.toYmd()).isEqualTo("20261231");
    }
}
