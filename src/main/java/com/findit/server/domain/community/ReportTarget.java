package com.findit.server.domain.community;

/** 신고 대상인 글이나 댓글. postId 는 대상이 속한 글이고, 글이면 id 와 같다. */
public record ReportTarget(Type type, String id, String postId) {

    public enum Type {
        POST, COMMENT
    }

    public static ReportTarget of(CommunityPost post) {
        return new ReportTarget(Type.POST, post.getId(), post.getId());
    }

    public static ReportTarget of(CommunityComment comment) {
        return new ReportTarget(Type.COMMENT, comment.getId(), comment.getPostId());
    }
}
