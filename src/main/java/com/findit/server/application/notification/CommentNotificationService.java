package com.findit.server.application.notification;

import com.findit.server.domain.community.CommunityComment;
import com.findit.server.domain.community.CommunityCommentRepository;
import com.findit.server.domain.community.CommunityPost;
import com.findit.server.domain.community.CommunityPostRepository;
import com.findit.server.domain.notification.Notification;
import com.findit.server.domain.notification.NotificationRepository;
import com.findit.server.domain.user.Viewer;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/** 새 댓글을 글 작성자와, 답글이면 답을 받는 사람에게 알린다. */
@Service
@RequiredArgsConstructor
public class CommentNotificationService {

    private static final Logger log = LoggerFactory.getLogger(CommentNotificationService.class);

    private final CommunityCommentRepository commentRepository;
    private final CommunityPostRepository postRepository;
    private final NotificationRepository notificationRepository;
    private final TransactionTemplate transaction;

    /** 커밋된 댓글의 알림을 만든다. 키워드 알림처럼 별도 트랜잭션이며, 실패하면 로그만 남기고 댓글은 그대로 둔다. */
    public void notifyNewComment(String commentId) {
        try {
            transaction.executeWithoutResult(status ->
                commentRepository.findById(commentId).ifPresent(comment ->
                    postRepository.findById(comment.getPostId()).ifPresent(post -> save(comment, post))));
        } catch (RuntimeException e) {
            log.error("댓글 {} 의 알림을 만들지 못했다", commentId, e);
        }
    }

    private void save(CommunityComment comment, CommunityPost post) {
        if (!post.isVisibleTo(Viewer.GUEST) || !comment.isVisibleTo(Viewer.GUEST)) {
            return;
        }
        String replyTo = comment.getReplyToAuthorId();
        if (replyTo != null && !comment.isAuthor(replyTo)) {
            notificationRepository.save(Notification.reply(replyTo, comment));
        }
        String postAuthor = post.getAuthorId();
        if (postAuthor != null && !comment.isAuthor(postAuthor) && !postAuthor.equals(replyTo)) {
            notificationRepository.save(Notification.comment(postAuthor, comment));
        }
    }
}
