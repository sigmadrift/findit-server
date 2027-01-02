package com.findit.server.presentation.community;

import com.findit.server.application.common.ApiResponse;
import com.findit.server.application.community.CommunityApplicationService;
import com.findit.server.application.community.CommunityCommentApplicationService;
import com.findit.server.application.community.CommunityLikeApplicationService;
import com.findit.server.application.community.CommunityReportService;
import com.findit.server.application.community.dto.CommentCreateRequest;
import com.findit.server.application.community.dto.LikeResponse;
import com.findit.server.application.community.dto.CommentResponse;
import com.findit.server.application.community.dto.CommunityPostCreateRequest;
import com.findit.server.application.community.dto.CommunityPostResponse;
import com.findit.server.application.community.dto.CommunityPostUpdateRequest;
import com.findit.server.application.community.dto.MyCommentResponse;
import com.findit.server.application.community.dto.ReportCreateRequest;
import com.findit.server.application.notification.CommentNotificationService;
import com.findit.server.domain.user.Viewer;
import com.findit.server.exception.UnauthorizedException;
import io.micrometer.core.annotation.Timed;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/community")
@RequiredArgsConstructor
@Tag(name = "Community", description = "커뮤니티 API")
@Validated
@Timed(value = "api.community", description = "Community API timer")
public class CommunityController {

    private final CommunityApplicationService communityService;
    private final CommunityCommentApplicationService commentService;
    private final CommunityLikeApplicationService likeService;
    private final CommunityReportService reportService;
    private final CommentNotificationService commentNotificationService;

    @GetMapping
    @Operation(summary = "게시글 페이지 목록",
        description = "페이지네이션 목록. tag 로 카테고리 필터, size 로 페이지당 개수(20/50 등).")
    public ResponseEntity<ApiResponse<List<CommunityPostResponse>>> list(
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(required = false) String tag) {
        Page<CommunityPostResponse> result = communityService.getPage(tag, page, size);
        return ResponseEntity.ok(ApiResponse.<List<CommunityPostResponse>>builder()
            .success(true)
            .message("OK")
            .data(result.getContent())
            .page(result.getNumber())
            .size(result.getSize())
            .totalElements(result.getTotalElements())
            .totalPages(result.getTotalPages())
            .build());
    }

    @GetMapping("/recent")
    @Operation(summary = "최근 게시글 목록", description = "최근 작성된 게시글을 조회합니다.")
    public ResponseEntity<ApiResponse<List<CommunityPostResponse>>> getRecent(
            @RequestParam(defaultValue = "10") @Min(1) @Max(100) int limit) {
        return ResponseEntity.ok(ApiResponse.success(communityService.getRecent(limit)));
    }

    @GetMapping("/me/posts")
    @Operation(summary = "내가 쓴 글", description = "로그인 사용자가 작성한 글을 최신순 페이지로 조회합니다.")
    public ResponseEntity<ApiResponse<List<CommunityPostResponse>>> myPosts(
            @AuthenticationPrincipal String userId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        if (userId == null) {
            throw new UnauthorizedException("로그인이 필요합니다.");
        }
        Page<CommunityPostResponse> result = communityService.getMyPosts(userId, page, size);
        return ResponseEntity.ok(ApiResponse.<List<CommunityPostResponse>>builder()
            .success(true)
            .message("OK")
            .data(result.getContent())
            .page(result.getNumber())
            .size(result.getSize())
            .totalElements(result.getTotalElements())
            .totalPages(result.getTotalPages())
            .build());
    }

    @GetMapping("/me/comments")
    @Operation(summary = "내가 쓴 댓글", description = "로그인 사용자가 작성한 댓글을 최신순(원문 제목 포함)으로 조회합니다.")
    public ResponseEntity<ApiResponse<List<MyCommentResponse>>> myComments(
            Viewer viewer) {
        return ResponseEntity.ok(ApiResponse.success(commentService.getMyComments(viewer)));
    }

    @GetMapping("/search")
    @Operation(summary = "게시글 검색", description = "제목/내용/태그로 검색합니다.")
    public ResponseEntity<ApiResponse<List<CommunityPostResponse>>> search(
            @RequestParam String keyword,
            @RequestParam(defaultValue = "50") @Min(1) @Max(100) int limit) {
        return ResponseEntity.ok(ApiResponse.success(communityService.search(keyword, limit)));
    }

    @GetMapping("/{id}")
    @Operation(summary = "게시글 상세", description = "ID로 게시글을 조회합니다(좋아요 수/내 상태 포함). 숨겨진 글은 작성자와 관리자가 아니면 404 입니다.")
    public ResponseEntity<ApiResponse<CommunityPostResponse>> getById(
            Viewer viewer,
            @PathVariable String id) {
        return ResponseEntity.ok(ApiResponse.success(communityService.getById(id, viewer)));
    }

    @PostMapping
    @Operation(summary = "게시글 작성", description = "로그인한 사용자가 게시글을 작성합니다.")
    public ResponseEntity<ApiResponse<CommunityPostResponse>> create(
            @AuthenticationPrincipal String userId,
            @RequestBody @Valid CommunityPostCreateRequest request) {
        if (userId == null) {
            throw new UnauthorizedException("로그인이 필요합니다.");
        }
        CommunityPostResponse created = communityService.create(userId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success("작성 성공", created));
    }

    @PutMapping("/{id}")
    @Operation(summary = "게시글 수정", description = "작성자 본인만 게시글을 수정합니다.")
    public ResponseEntity<ApiResponse<CommunityPostResponse>> update(
            Viewer viewer,
            @PathVariable String id,
            @RequestBody @Valid CommunityPostUpdateRequest request) {
        return ResponseEntity.ok(
            ApiResponse.success("수정 성공", communityService.update(viewer, id, request)));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "게시글 삭제", description = "작성자 본인만 게시글을 삭제합니다.")
    public ResponseEntity<ApiResponse<Void>> delete(
            @AuthenticationPrincipal String userId,
            @PathVariable String id) {
        if (userId == null) {
            throw new UnauthorizedException("로그인이 필요합니다.");
        }
        communityService.delete(userId, id);
        return ResponseEntity.ok(ApiResponse.success("삭제 성공", null));
    }

    @GetMapping("/{postId}/comments")
    @Operation(summary = "댓글 목록", description = "뿌리 댓글은 작성순이고 각 뿌리 바로 뒤에 그 답글이 작성순으로 옵니다. 읽을 수 없는 비밀 댓글은 content=null, readable=false 입니다.")
    public ResponseEntity<ApiResponse<List<CommentResponse>>> getComments(
            Viewer viewer,
            @PathVariable String postId) {
        return ResponseEntity.ok(ApiResponse.success(commentService.getByPost(postId, viewer)));
    }

    @PostMapping("/{postId}/comments")
    @Operation(summary = "댓글 작성",
        description = "로그인한 사용자가 댓글을 작성합니다. parentId 를 주면 답글이 됩니다. "
            + "parentId 가 다른 글의 댓글이면 400, 없거나 숨겨진 댓글이면 404 입니다.")
    public ResponseEntity<ApiResponse<CommentResponse>> createComment(
            Viewer viewer,
            @PathVariable String postId,
            @RequestBody @Valid CommentCreateRequest request) {
        CommentResponse created = commentService.create(viewer, postId, request);
        commentNotificationService.notifyNewComment(created.id());
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success("작성 성공", created));
    }

    @DeleteMapping("/comments/{commentId}")
    @Operation(summary = "댓글 삭제", description = "작성자 본인만 댓글을 삭제합니다. 답글도 함께 지워집니다.")
    public ResponseEntity<ApiResponse<Void>> deleteComment(
            @AuthenticationPrincipal String userId,
            @PathVariable String commentId) {
        if (userId == null) {
            throw new UnauthorizedException("로그인이 필요합니다.");
        }
        commentService.delete(userId, commentId);
        return ResponseEntity.ok(ApiResponse.success("삭제 성공", null));
    }

    @PostMapping("/{postId}/likes")
    @Operation(summary = "좋아요", description = "게시글에 좋아요(공감)합니다.")
    public ResponseEntity<ApiResponse<LikeResponse>> like(
            Viewer viewer,
            @PathVariable String postId) {
        return ResponseEntity.ok(ApiResponse.success(likeService.like(viewer, postId)));
    }

    @DeleteMapping("/{postId}/likes")
    @Operation(summary = "좋아요 취소", description = "게시글 좋아요를 취소합니다.")
    public ResponseEntity<ApiResponse<LikeResponse>> unlike(
            Viewer viewer,
            @PathVariable String postId) {
        return ResponseEntity.ok(ApiResponse.success(likeService.unlike(viewer, postId)));
    }

    @PostMapping("/{postId}/reports")
    @Operation(summary = "게시글 신고",
        description = "한 사람이 한 글을 한 번 신고합니다. 본인 글은 400, 이미 신고했으면 409, 없는 글은 404 입니다. "
            + "판정되지 않은 신고가 기준 수만큼 쌓이면 글이 숨겨집니다.")
    public ResponseEntity<ApiResponse<Void>> reportPost(
            Viewer viewer,
            @PathVariable String postId,
            @RequestBody @Valid ReportCreateRequest request) {
        reportService.reportPost(viewer, postId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success("신고했습니다.", null));
    }

    @PostMapping("/comments/{commentId}/reports")
    @Operation(summary = "댓글 신고", description = "규칙은 게시글 신고와 같습니다.")
    public ResponseEntity<ApiResponse<Void>> reportComment(
            Viewer viewer,
            @PathVariable String commentId,
            @RequestBody @Valid ReportCreateRequest request) {
        reportService.reportComment(viewer, commentId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success("신고했습니다.", null));
    }
}
