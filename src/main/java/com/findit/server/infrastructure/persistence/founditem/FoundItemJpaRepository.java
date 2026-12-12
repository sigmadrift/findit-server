package com.findit.server.infrastructure.persistence.founditem;

import com.findit.server.domain.founditem.FoundItem;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface FoundItemJpaRepository extends JpaRepository<FoundItem, String>, FoundItemJpaRepositoryCustom {
    
    List<FoundItem> findByPrdtClNm(String prdtClNm);
    
    List<FoundItem> findByFdYmdBetween(String start, String end);
    
    Optional<FoundItem> findByAtcId(String atcId); // 새로운 ID 필드용 메서드 추가
    
    boolean existsByAtcId(String atcId); // 새로운 ID 필드용 메서드 추가

    @Query("SELECT f.atcId FROM FoundItem f WHERE f.atcId IN :atcIds")
    List<String> findExistingAtcIds(@Param("atcIds") Collection<String> atcIds);

    /** source 는 엔티티에 매핑돼 있지 않아 네이티브 쿼리로 지운다. */
    @Modifying
    @Query(value = "DELETE FROM found_items WHERE source = :source AND atc_id IN (:atcIds)", nativeQuery = true)
    int deleteBySource(@Param("source") String source, @Param("atcIds") Collection<String> atcIds);
    
    @Query("SELECT f FROM FoundItem f WHERE LOWER(f.fdSbjt) LIKE LOWER(CONCAT('%', :keyword, '%')) OR LOWER(f.depPlace) LIKE LOWER(CONCAT('%', :keyword, '%')) OR LOWER(f.fdPrdtNm) LIKE LOWER(CONCAT('%', :keyword, '%')) OR LOWER(f.prdtClNm) LIKE LOWER(CONCAT('%', :keyword, '%'))")
    List<FoundItem> searchByKeyword(@Param("keyword") String keyword);

    @Query("SELECT f FROM FoundItem f WHERE LOWER(f.fdSbjt) LIKE LOWER(CONCAT('%', :keyword, '%')) OR LOWER(f.depPlace) LIKE LOWER(CONCAT('%', :keyword, '%')) OR LOWER(f.fdPrdtNm) LIKE LOWER(CONCAT('%', :keyword, '%')) OR LOWER(f.prdtClNm) LIKE LOWER(CONCAT('%', :keyword, '%'))")
    Page<FoundItem> searchByKeyword(@Param("keyword") String keyword, Pageable pageable);
    
    @Query("SELECT f FROM FoundItem f WHERE f.prdtClNm = :prdtClNm AND f.fdYmd >= :startDate")
    List<FoundItem> findRecentFoundItemsByType(@Param("prdtClNm") String prdtClNm, @Param("startDate") String startDate);
}
