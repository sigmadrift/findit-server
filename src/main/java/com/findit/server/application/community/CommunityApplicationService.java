package com.findit.server.application.community;

import com.findit.server.application.community.dto.CommunityPostCreateRequest;
import com.findit.server.application.community.dto.CommunityPostResponse;
import com.findit.server.application.community.dto.CommunityPostUpdateRequest;
import com.findit.server.application.profile.ProfileApplicationService;
import com.findit.server.domain.community.CommunityLikeRepository;
import com.findit.server.domain.community.CommunityPost;
import com.findit.server.domain.community.CommunityPostRepository;
import com.findit.server.domain.community.ReportTarget;
import com.findit.server.domain.user.Viewer;
import com.findit.server.exception.ForbiddenException;
import com.findit.server.infrastructure.storage.UploadedPhotos;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CommunityApplicationService {

    private final CommunityPostRepository communityPostRepository;
    private final CommunityLikeRepository communityLikeRepository;
    private final ProfileApplicationService profileService;
    private final VisiblePosts visiblePosts;
    private final LockedContent lockedContent;
    private final UploadedPhotos uploadedPhotos;

    @Transactional(readOnly = true)
    public List<CommunityPostResponse> getRecent(int limit) {
        Pageable pageable = PageRequest.of(0, Math.clamp(limit, 1, 100));
        return communityPostRepository.findRecent(pageable).stream()
            .map(CommunityPostResponse::fromEntity)
            .toList();
    }

    @Transactional(readOnly = true)
    public List<CommunityPostResponse> search(String keyword, int limit) {
        Pageable pageable = PageRequest.of(0, Math.clamp(limit, 1, 100));
        return communityPostRepository.search(keyword, pageable).stream()
            .map(CommunityPostResponse::fromEntity)
            .toList();
    }

    /** 페이지 조회. tag 가 null/빈값이면 전체, 아니면 해당 태그만. 최신순. */
    @Transactional(readOnly = true)
    public Page<CommunityPostResponse> getPage(String tag, int page, int size) {
        int p = Math.max(0, page);
        int s = Math.clamp(size, 1, 100);
        Pageable pageable = PageRequest.of(p, s, Sort.by(Sort.Direction.DESC, "createdAt"));
        return communityPostRepository.findPage(tag, pageable)
            .map(CommunityPostResponse::fromEntity);
    }

    /** 내가 쓴 글(작성자별 페이지, 최신순). */
    @Transactional(readOnly = true)
    public Page<CommunityPostResponse> getMyPosts(String authorId, int page, int size) {
        int p = Math.max(0, page);
        int s = Math.clamp(size, 1, 100);
        Pageable pageable = PageRequest.of(p, s, Sort.by(Sort.Direction.DESC, "createdAt"));
        return communityPostRepository.findByAuthor(authorId, pageable)
            .map(CommunityPostResponse::fromEntity);
    }

    /** 상세 조회. 좋아요 수 + (로그인 시) 내가 좋아요한 상태 포함. */
    @Transactional(readOnly = true)
    public CommunityPostResponse getById(String id, Viewer viewer) {
        CommunityPost post = visiblePosts.require(id, viewer);
        long likeCount = communityLikeRepository.countByPostId(id);
        boolean liked = viewer.userId() != null
            && communityLikeRepository.existsByUserIdAndPostId(viewer.userId(), id);
        return CommunityPostResponse.fromEntity(post, likeCount, liked);
    }

    @Transactional
    public CommunityPostResponse create(String authorId, CommunityPostCreateRequest request) {
        CommunityPost post = CommunityPost.create(
            request.title(), request.content(), request.tag(), authorId,
            profileService.requireNickname(authorId), request.imageUrls());
        uploadedPhotos.requireOwn(authorId, post.getImageUrls());
        return CommunityPostResponse.fromEntity(communityPostRepository.save(post));
    }

    @Transactional
    public CommunityPostResponse update(Viewer viewer, String id,
                                        CommunityPostUpdateRequest request) {
        communityPostRepository.lock(id); // 동시에 들어온 수정이 붙인 사진까지 보고 빠진 사진을 고른다.
        CommunityPost post = visiblePosts.require(id, viewer);
        if (!post.isAuthor(viewer.userId())) {
            throw new ForbiddenException("본인이 작성한 글만 수정할 수 있습니다.");
        }
        List<String> previousImageUrls = post.getImageUrls();
        post.update(request.title(), request.content(), request.tag(), request.imageUrls());
        uploadedPhotos.requireOwn(post.getAuthorId(), post.getImageUrls());
        uploadedPhotos.discardUnused(post.getAuthorId(), previousImageUrls);
        return CommunityPostResponse.fromEntity(communityPostRepository.save(post));
    }

    @Transactional
    public void delete(String userId, String id) {
        CommunityPost post = lockedContent.post(id);
        if (!post.isAuthor(userId)) {
            throw new ForbiddenException("본인이 작성한 글만 삭제할 수 있습니다.");
        }
        lockedContent.remove(ReportTarget.of(post));
    }
}
