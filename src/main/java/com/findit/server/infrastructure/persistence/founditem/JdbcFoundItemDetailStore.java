package com.findit.server.infrastructure.persistence.founditem;

import com.findit.server.domain.founditem.FoundItemDetail;
import com.findit.server.domain.founditem.FoundItemDetailStore;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** 상세 컬럼은 엔티티에 매핑하지 않는다. 목록·검색이 읽을 일이 없고 수집 upsert 가 건드리지 않아야 한다. */
@Repository
@RequiredArgsConstructor
public class JdbcFoundItemDetailStore implements FoundItemDetailStore {

    private final JdbcTemplate jdbc;

    @Override
    public Optional<Stored> find(String atcId) {
        return jdbc.query("""
            SELECT source, fd_sn, tel, org_nm, fd_place, fd_hor, cste_ste_nm, keep_orgn_se_nm, uniq, detail_fetched_at
            FROM found_items WHERE atc_id = ?
            """, (rs, rowNum) -> {
                Timestamp fetchedAt = rs.getTimestamp("detail_fetched_at");
                return new Stored(rs.getString("source"), rs.getString("fd_sn"),
                    new FoundItemDetail(rs.getString("tel"), rs.getString("org_nm"), rs.getString("fd_place"),
                        rs.getString("fd_hor"), rs.getString("cste_ste_nm"), rs.getString("keep_orgn_se_nm"),
                        rs.getString("uniq")),
                    fetchedAt == null ? null : fetchedAt.toInstant());
            }, atcId).stream().findFirst();
    }

    @Override
    public void save(String atcId, FoundItemDetail detail, Instant fetchedAt) {
        jdbc.update("""
            UPDATE found_items
            SET tel = ?, org_nm = ?, fd_place = ?, fd_hor = ?, cste_ste_nm = ?, keep_orgn_se_nm = ?, uniq = ?,
                detail_fetched_at = ?
            WHERE atc_id = ?
            """, detail.tel(), detail.orgNm(), detail.fdPlace(), detail.fdHor(), detail.csteSteNm(),
            detail.keepOrgnSeNm(), detail.uniq(), Timestamp.from(fetchedAt), atcId);
    }
}
