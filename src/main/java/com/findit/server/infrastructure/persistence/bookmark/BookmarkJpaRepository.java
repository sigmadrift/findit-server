package com.findit.server.infrastructure.persistence.bookmark;

import com.findit.server.domain.bookmark.Bookmark;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public interface BookmarkJpaRepository extends JpaRepository<Bookmark, String> {

    Optional<Bookmark> findByUserIdAndItemId(String userId, String itemId);

    List<Bookmark> findByUserIdOrderByCreatedAtDesc(String userId);

    @Query("SELECT b.itemId FROM Bookmark b WHERE b.userId = :userId")
    List<String> findItemIdsByUserId(String userId);

    @Transactional
    void deleteByUserIdAndItemId(String userId, String itemId);
}
