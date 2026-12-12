package com.findit.server.infrastructure.persistence.lostitem;

import com.findit.server.domain.lostitem.LostItem;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.BatchPreparedStatementSetter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.List;

@Repository
@RequiredArgsConstructor
public class LostItemJpaRepositoryImpl implements LostItemJpaRepositoryCustom {

    private final JdbcTemplate jdbcTemplate;

    @Override
    @Transactional
    public void upsertBatch(String source, List<LostItem> items) {
        if (items.isEmpty()) return;
        // 다른 출처가 먼저 저장한 행은 건드리지 않는다(WHERE).
        final String sql = """
                INSERT INTO lost_items (atc_id, prdt_cl_nm, lst_place, lst_ymd, lst_prdt_nm, lst_sbjt, rnum, source)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (atc_id) DO UPDATE SET
                  prdt_cl_nm = EXCLUDED.prdt_cl_nm,
                  lst_place  = EXCLUDED.lst_place,
                  lst_ymd    = EXCLUDED.lst_ymd,
                  lst_prdt_nm= EXCLUDED.lst_prdt_nm,
                  lst_sbjt   = EXCLUDED.lst_sbjt,
                  rnum       = EXCLUDED.rnum
                WHERE lost_items.source = EXCLUDED.source
                """;
        jdbcTemplate.batchUpdate(sql, new BatchPreparedStatementSetter() {
            @Override
            public void setValues(PreparedStatement ps, int i) throws SQLException {
                LostItem item = items.get(i);
                ps.setString(1, item.getAtcId());
                ps.setString(2, item.getPrdtClNm());
                ps.setString(3, item.getLstPlace());
                ps.setString(4, item.getLstYmd());
                ps.setString(5, item.getLstPrdtNm());
                ps.setString(6, item.getLstSbjt());
                ps.setString(7, item.getRnum());
                ps.setString(8, source);
            }

            @Override
            public int getBatchSize() {
                return items.size();
            }
        });
    }
}
