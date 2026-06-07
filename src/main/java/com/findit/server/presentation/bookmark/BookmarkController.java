package com.findit.server.presentation.bookmark;

import com.findit.server.application.bookmark.BookmarkApplicationService;
import com.findit.server.application.bookmark.dto.BookmarkRequest;
import com.findit.server.application.bookmark.dto.BookmarkResponse;
import com.findit.server.application.common.ApiResponse;
import com.findit.server.exception.UnauthorizedException;
import io.micrometer.core.annotation.Timed;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/bookmarks")
@RequiredArgsConstructor
@Tag(name = "Bookmark", description = "북마크 API")
@Timed(value = "api.bookmarks", description = "Bookmark API timer")
public class BookmarkController {

    private final BookmarkApplicationService bookmarkService;

    @GetMapping
    @Operation(summary = "내 북마크 목록", description = "북마크한 아이템을 최신순으로 조회합니다.")
    public ResponseEntity<ApiResponse<List<BookmarkResponse>>> list(
            @AuthenticationPrincipal String userId) {
        requireLogin(userId);
        return ResponseEntity.ok(ApiResponse.success(bookmarkService.list(userId)));
    }

    @GetMapping("/ids")
    @Operation(summary = "내 북마크 아이템 ID 목록", description = "카드 북마크 여부 표시용.")
    public ResponseEntity<ApiResponse<List<String>>> ids(
            @AuthenticationPrincipal String userId) {
        requireLogin(userId);
        return ResponseEntity.ok(ApiResponse.success(bookmarkService.myItemIds(userId)));
    }

    @PostMapping
    @Operation(summary = "북마크 추가", description = "아이템을 북마크합니다(멱등).")
    public ResponseEntity<ApiResponse<BookmarkResponse>> add(
            @AuthenticationPrincipal String userId,
            @RequestBody @Valid BookmarkRequest request) {
        requireLogin(userId);
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(ApiResponse.success("북마크 추가", bookmarkService.add(userId, request)));
    }

    @DeleteMapping("/{itemId}")
    @Operation(summary = "북마크 해제", description = "아이템 북마크를 해제합니다.")
    public ResponseEntity<ApiResponse<Void>> remove(
            @AuthenticationPrincipal String userId,
            @PathVariable String itemId) {
        requireLogin(userId);
        bookmarkService.remove(userId, itemId);
        return ResponseEntity.ok(ApiResponse.success("북마크 해제", null));
    }

    private void requireLogin(String userId) {
        if (userId == null) {
            throw new UnauthorizedException("로그인이 필요합니다.");
        }
    }
}
