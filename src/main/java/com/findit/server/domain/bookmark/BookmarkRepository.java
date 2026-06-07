package com.findit.server.domain.bookmark;

import java.util.List;
import java.util.Optional;

public interface BookmarkRepository {

    Optional<Bookmark> findByUserIdAndItemId(String userId, String itemId);

    List<Bookmark> findByUserIdOrderByCreatedAtDesc(String userId);

    List<String> findItemIdsByUserId(String userId);

    Bookmark save(Bookmark bookmark);

    void deleteByUserIdAndItemId(String userId, String itemId);
}
