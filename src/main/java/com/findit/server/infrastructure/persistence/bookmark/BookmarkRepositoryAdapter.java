package com.findit.server.infrastructure.persistence.bookmark;

import com.findit.server.domain.bookmark.Bookmark;
import com.findit.server.domain.bookmark.BookmarkRepository;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class BookmarkRepositoryAdapter implements BookmarkRepository {

    private final BookmarkJpaRepository jpaRepository;

    @Override
    public Optional<Bookmark> findByUserIdAndItemId(String userId, String itemId) {
        return jpaRepository.findByUserIdAndItemId(userId, itemId);
    }

    @Override
    public List<Bookmark> findByUserIdOrderByCreatedAtDesc(String userId) {
        return jpaRepository.findByUserIdOrderByCreatedAtDesc(userId);
    }

    @Override
    public List<String> findItemIdsByUserId(String userId) {
        return jpaRepository.findItemIdsByUserId(userId);
    }

    @Override
    public Bookmark save(Bookmark bookmark) {
        return jpaRepository.save(bookmark);
    }

    @Override
    public void deleteByUserIdAndItemId(String userId, String itemId) {
        jpaRepository.deleteByUserIdAndItemId(userId, itemId);
    }
}
