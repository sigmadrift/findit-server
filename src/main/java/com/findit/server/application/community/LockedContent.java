package com.findit.server.application.community;

import com.findit.server.domain.community.CommunityComment;
import com.findit.server.domain.community.CommunityCommentRepository;
import com.findit.server.domain.community.CommunityPost;
import com.findit.server.domain.community.CommunityPostRepository;
import com.findit.server.domain.community.ReportTarget;
import com.findit.server.exception.ResourceNotFoundException;
import com.findit.server.infrastructure.persistence.community.CommunityReportRepository;
import com.findit.server.infrastructure.storage.UploadedPhotos;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 글 행을 잠근 채 글과 댓글을 읽고 지운다. 댓글 작성·신고·판정·삭제가 모두 이것을 거쳐 한 글 안에서 차례로 일어난다.
 * 잠그지 않으면 동시에 들어온 신고가 서로를 세지 못하고, 지워진 대상에 신고가 남고, 지워지는 댓글에 답글이 달린다.
 */
@Component
@RequiredArgsConstructor
@Transactional(propagation = Propagation.MANDATORY)
public class LockedContent {

    private final CommunityPostRepository postRepository;
    private final CommunityCommentRepository commentRepository;
    private final CommunityReportRepository reportRepository;
    private final UploadedPhotos uploadedPhotos;

    public CommunityPost post(String postId) {
        postRepository.lock(postId);
        return postRepository.findById(postId)
            .orElseThrow(() -> new ResourceNotFoundException("CommunityPost", "id", postId));
    }

    public CommunityComment comment(String commentId) {
        commentRepository.findPostId(commentId).ifPresent(postRepository::lock);
        return commentRepository.findById(commentId)
            .orElseThrow(() -> new ResourceNotFoundException("CommunityComment", "id", commentId));
    }

    /** 대상을 지운다. 판정을 기다리던 신고도 지운다. 글을 지우면 그 글의 댓글과 댓글 신고, 사진 파일까지, 댓글을 지우면 그 답글과 답글 신고까지 포함한다. */
    public void remove(ReportTarget target) {
        reportRepository.discardOpen(target);
        switch (target.type()) {
            case POST -> {
                CommunityPost post = post(target.id());
                uploadedPhotos.discardUnused(post.getAuthorId(), post.getImageUrls());
                postRepository.deleteById(post.getId());
            }
            case COMMENT -> commentRepository.deleteById(target.id());
        }
    }
}
