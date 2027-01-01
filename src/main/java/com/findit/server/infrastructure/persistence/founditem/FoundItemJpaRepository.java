package com.findit.server.infrastructure.persistence.founditem;

import com.findit.server.domain.founditem.FoundItem;
import com.findit.server.domain.founditem.FoundItemGroup;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface FoundItemJpaRepository extends JpaRepository<FoundItem, String>, JpaSpecificationExecutor<FoundItem>, FoundItemJpaRepositoryCustom {
    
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
    
    @Query("SELECT f FROM FoundItem f WHERE f.prdtClNm = :prdtClNm AND f.fdYmd >= :startDate")
    List<FoundItem> findRecentFoundItemsByType(@Param("prdtClNm") String prdtClNm, @Param("startDate") String startDate);

    @Query("SELECT new com.findit.server.domain.founditem.FoundItemGroup(f.depPlace, COUNT(f), MAX(f.fdYmd)) FROM FoundItem f WHERE f.prdtClNm NOT IN :excluded GROUP BY f.depPlace")
    List<FoundItemGroup> groupByPlaceExcluding(@Param("excluded") Collection<String> excludedCategories);

    @Query("SELECT new com.findit.server.domain.founditem.FoundItemGroup(f.prdtClNm, COUNT(f), MAX(f.fdYmd)) FROM FoundItem f GROUP BY f.prdtClNm")
    List<FoundItemGroup> groupByCategory();

    List<FoundItem> findByDepPlaceOrderByFdYmdDescAtcIdDesc(String depPlace, Limit limit);

    List<FoundItem> findByPrdtClNmInOrderByFdYmdDescAtcIdDesc(Collection<String> prdtClNms, Limit limit);
}
