package com.findit.server.application.bookmark;

import com.findit.server.application.bookmark.dto.BookmarkRequest;
import com.findit.server.application.bookmark.dto.BookmarkResponse;
import com.findit.server.domain.bookmark.Bookmark;
import com.findit.server.domain.bookmark.BookmarkRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class BookmarkApplicationService {

    private final BookmarkRepository bookmarkRepository;

    /** 북마크 추가(이미 있으면 그대로 반환 — 멱등). */
    @Transactional
    public BookmarkResponse add(String userId, BookmarkRequest req) {
        return BookmarkResponse.fromEntity(
            bookmarkRepository.findByUserIdAndItemId(userId, req.itemId())
                .orElseGet(() -> bookmarkRepository.save(Bookmark.create(
                    userId, req.itemId(), req.itemType(), req.name(), req.place(),
                    req.imageUrl(), req.category(), req.itemDate()))));
    }

    @Transactional
    public void remove(String userId, String itemId) {
        bookmarkRepository.deleteByUserIdAndItemId(userId, itemId);
    }

    @Transactional(readOnly = true)
    public List<BookmarkResponse> list(String userId) {
        return bookmarkRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
            .map(BookmarkResponse::fromEntity)
            .toList();
    }

    /** 카드에 북마크 여부 표시용: 내가 북마크한 아이템 ID 목록. */
    @Transactional(readOnly = true)
    public List<String> myItemIds(String userId) {
        return bookmarkRepository.findItemIdsByUserId(userId);
    }
}
