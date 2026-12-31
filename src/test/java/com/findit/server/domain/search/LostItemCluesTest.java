package com.findit.server.domain.search;

import static org.assertj.core.api.Assertions.assertThat;

import com.findit.server.domain.search.LostItemClues.Color;
import com.findit.server.domain.search.LostItemClues.Word;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class LostItemCluesTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', nullValues = "없음", value = {
        "셀린느 카드지갑            | 지갑 > 여성용 지갑       | 셀린느,카드지갑",
        "빈폴지갑                   | 지갑 > 남성용 지갑       | 빈폴",
        "검정색빈폴지갑             | 지갑 > 남성용 지갑       | 빈폴",
        "빈폴반지갑                 | 지갑 > 남성용 지갑       | 빈폴,반지갑",
        "카드 지갑                  | 지갑 > 기타 지갑         | 카드지갑",
        "검정색 여성지갑            | 지갑 > 여성용 지갑       | 없음",
        "지갑                       | 지갑 > 기타 지갑         | 없음",
        "검은색 지갑 분실물         | 지갑 > 기타 지갑         | 없음",
        "&#40;구찌&#41;지갑         | 지갑 > 여성용 지갑       | 구찌",
        "삼성핸드폰                 | 휴대폰 > 삼성휴대폰      | 없음",
        "갤럭시S24                  | 휴대폰 > 삼성휴대폰      | 갤럭시,s24",
        "아이폰 15 프로 1개         | 휴대폰 > 아이폰          | 아이폰15",
        "에어팟프로2                | 전자기기 > 무선이어폰    | 에어팟,에어팟프로",
        "블루투스 이어폰            | 전자기기 > 무선이어폰    | 블루투스",
        "자동차운전면허증           | 증명서 > 면허증          | 없음",
        "우산                       | 기타물품 > 기타물품      | 우산",
        "우산 1개                   | 기타물품 > 기타          | 우산"
    })
    void 이름에서_색과_분류를_되풀이한_말과_군말을_뺀_낱말만_남긴다(String name, String category, String expected) {
        List<String> words = LostItemClues.of(name, category, null).words().stream().map(Word::text).toList();

        assertThat(words).isEqualTo(expected == null ? List.of() : List.of(expected.split(",")));
    }

    @Test
    void 이름이_없어도_분류와_신고_문장의_색은_남는다() {
        LostItemClues clues = LostItemClues.of(null, "지갑 > 남성용 지갑", "지갑(블랙(검정)색)을 분실하였습니다.");

        assertThat(clues.words()).isEmpty();
        assertThat(clues.category()).isEqualTo("지갑 > 남성용 지갑");
        assertThat(clues.color()).isEqualTo(colorOf("검정"));
    }

    @ParameterizedTest
    @CsvSource({
        "블랙(검정), 까만", "화이트(흰), 하얀색", "그레이(회), 회색", "브라운(갈), 갈색", "블루(파랑), 네이비",
        "그린(초록), 녹색", "핑크(연한핑크), 분홍", "엘로우(노랑), 노란", "코발트(짙은청록), 청록색",
        "레드(빨강), red", "바이올렛(보라), 보라색", "오렌지(주황), 주황색", "실버(은), 은색"
    })
    void 습득물의_공식_색_이름과_신고에_쓰는_색_낱말은_같은_색이다(String official, String written) {
        assertThat(colorOf(written)).isNotNull().isEqualTo(colorOf(official));
    }

    @ParameterizedTest
    @ValueSource(strings = {"블루투스 이어폰", "블랙야크 배낭", "credit card", "기타", "지갑"})
    void 색이_아닌_말은_색으로_읽지_않는다(String text) {
        assertThat(colorOf(text)).isNull();
    }

    @Test
    void 색이_여럿이면_이름에_먼저_나온_색이다() {
        assertThat(LostItemClues.of("검은색 지갑(빨간 안감)", "지갑 > 기타 지갑", "갈색").color()).isEqualTo(colorOf("검정"));
    }

    @Test
    void 기타_분류는_단서로_쓰지_않는다() {
        LostItemClues otherMinor = LostItemClues.of("구찌", "지갑 > 기타 지갑", null);
        assertThat(otherMinor.category()).isNull();
        assertThat(otherMinor.majorCategory()).isEqualTo("지갑");

        LostItemClues otherMajor = LostItemClues.of("구찌", "기타물품 > 기타물품", null);
        assertThat(otherMajor.category()).isNull();
        assertThat(otherMajor.majorCategory()).isNull();

        // 대분류는 기타여도 "안경" 은 무슨 물건인지 말해 준다.
        assertThat(LostItemClues.of("안경", "기타물품 > 안경", null).category()).isEqualTo("기타물품 > 안경");
    }

    private static Color colorOf(String text) {
        return LostItemClues.of(text, "기타물품 > 기타", null).color();
    }
}
