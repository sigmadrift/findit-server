package com.findit.server.infrastructure.persistence.founditem;

import com.findit.server.domain.founditem.FoundItem;
import com.findit.server.domain.founditem.SimilarFoundItems;
import com.findit.server.domain.search.LostItemClues;
import com.findit.server.domain.search.LostItemClues.Word;
import com.findit.server.infrastructure.persistence.ContainsPattern;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * 점수를 SQL 에서 매긴다. 후보를 최신순으로 잘라 자바에서 매기면, 잃어버린 직후에 들어와
 * 가장 그럴듯한 물건이 오래됐다는 이유로 먼저 잘린다.
 */
@Repository
@RequiredArgsConstructor
public class JdbcSimilarFoundItems implements SimilarFoundItems {

    private final NamedParameterJdbcTemplate jdbc;
    private final FoundItemJpaRepository foundItems;

    private record Row(String atcId, List<String> reasons, long total) {
    }

    @Override
    public Ranking rank(LostItemClues clues, String fromYmd, int size) {
        if (clues.category() == null && clues.majorCategory() == null && clues.words().isEmpty()) {
            return new Ranking(0, List.of());
        }
        MapSqlParameterSource params = new MapSqlParameterSource()
            .addValue("fromYmd", fromYmd)
            .addValue("size", size);
        List<Row> rows = jdbc.query(sql(clues, params), params, (rs, rowNum) -> row(clues, rs));

        Map<String, FoundItem> byId = foundItems.findAllById(rows.stream().map(Row::atcId).toList()).stream()
            .collect(Collectors.toMap(FoundItem::getAtcId, Function.identity()));
        return new Ranking(
            rows.isEmpty() ? 0 : rows.get(0).total(),
            rows.stream().map(row -> new Match(byId.get(row.atcId()), row.reasons())).toList());
    }

    /** 단서가 없는 항목은 false 로 채운다. */
    private static String sql(LostItemClues clues, MapSqlParameterSource params) {
        List<Word> words = clues.words();
        String wordColumns = IntStream.range(0, words.size())
            .mapToObj(i -> ", " + anyVariant(words.get(i), i, params) + " AS word" + i)
            .collect(Collectors.joining());
        String anyWord = IntStream.range(0, words.size())
            .mapToObj(i -> " OR word" + i)
            .collect(Collectors.joining());
        String wordCount = IntStream.range(0, words.size())
            .mapToObj(i -> " + CASE WHEN word" + i + " THEN 1 ELSE 0 END")
            .collect(Collectors.joining());

        return """
            SELECT scored.*, count(*) OVER () AS total
            FROM (
                SELECT counted.*,
                       CASE WHEN same_category THEN %d WHEN same_major THEN %d ELSE 0 END
                       + CASE WHEN same_color THEN %d ELSE 0 END
                       + %d * LEAST(%d, word_count) AS score
                FROM (
                    SELECT compared.*, 0%s AS word_count
                    FROM (
                        SELECT atc_id, fd_ymd,
                               %s AS same_category,
                               %s AS same_major,
                               %s AS same_color%s
                        FROM found_items
                        WHERE fd_ymd >= :fromYmd
                    ) compared
                    WHERE same_category OR same_major%s
                ) counted
            ) scored
            WHERE score >= %d
            ORDER BY score DESC, word_count DESC, fd_ymd DESC, atc_id DESC
            LIMIT :size
            """.formatted(
                LostItemClues.SAME_CATEGORY, LostItemClues.SAME_MAJOR_CATEGORY, LostItemClues.SAME_COLOR,
                LostItemClues.SAME_WORD, LostItemClues.MAX_COUNTED_WORDS, wordCount,
                sameCategory(clues, params), sameMajor(clues, params), sameColor(clues, params), wordColumns,
                anyWord, LostItemClues.MIN_SCORE);
    }

    private static String sameCategory(LostItemClues clues, MapSqlParameterSource params) {
        if (clues.category() == null) {
            return "false";
        }
        params.addValue("category", clues.category());
        return "prdt_cl_nm = :category";
    }

    private static String sameMajor(LostItemClues clues, MapSqlParameterSource params) {
        if (clues.majorCategory() == null) {
            return "false";
        }
        params.addValue("major", clues.majorCategory());
        params.addValue("majorPrefix", ContainsPattern.escape(clues.majorCategory()) + " >%");
        return "(prdt_cl_nm = :major OR prdt_cl_nm LIKE :majorPrefix)";
    }

    private static String sameColor(LostItemClues clues, MapSqlParameterSource params) {
        if (clues.color() == null) {
            return "false";
        }
        params.addValue("colorName", clues.color().inColorName());
        params.addValue("colorText", clues.color().inText());
        return "CASE WHEN coalesce(clr_nm, '') IN ('', '기타')"
            + " THEN lower(fd_prdt_nm) ~ :colorText ELSE clr_nm ~ :colorName END";
    }

    private static String anyVariant(Word word, int index, MapSqlParameterSource params) {
        List<String> conditions = new ArrayList<>();
        for (String variant : word.variants()) {
            String param = "word" + index + "_" + conditions.size();
            params.addValue(param, ContainsPattern.of(variant));
            // 모든 행에서 도는 조건이라, 소문자로 바꿀 필요가 없는 한글 낱말은 lower() 를 건너뛴다.
            boolean hasLatin = variant.chars().anyMatch(c -> c >= 'a' && c <= 'z');
            conditions.add((hasLatin ? "lower(fd_prdt_nm)" : "fd_prdt_nm") + " LIKE :" + param);
        }
        return "(" + String.join(" OR ", conditions) + ")";
    }

    private static Row row(LostItemClues clues, ResultSet rs) throws SQLException {
        List<String> reasons = new ArrayList<>();
        if (rs.getBoolean("same_category")) {
            reasons.add("분류");
        }
        if (rs.getBoolean("same_color")) {
            reasons.add("색");
        }
        for (int i = 0; i < clues.words().size(); i++) {
            if (rs.getBoolean("word" + i)) {
                reasons.add(clues.words().get(i).text());
            }
        }
        return new Row(rs.getString("atc_id"), List.copyOf(reasons), rs.getLong("total"));
    }
}
