package com.findit.server.infrastructure.persistence.community;

import com.findit.server.domain.community.CommunityComment;
import com.findit.server.domain.community.CommunityCommentRepository;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class CommunityCommentRepositoryAdapter implements CommunityCommentRepository {

    private final CommunityCommentJpaRepository jpaRepository;

    @Override
    public Optional<CommunityComment> findById(String id) {
        return jpaRepository.findById(id);
    }

    @Override
    public Optional<String> findPostId(String commentId) {
        return jpaRepository.findPostIdById(commentId);
    }

    @Override
    public List<CommunityComment> findByPostIdOrderByCreatedAtAsc(String postId) {
        return jpaRepository.findByPostIdOrderByCreatedAtAsc(postId);
    }

    @Override
    public List<CommunityComment> findByAuthor(String authorId, Pageable pageable) {
        return jpaRepository.findByAuthorIdOrderByCreatedAtDesc(authorId, pageable);
    }

    @Override
    public CommunityComment save(CommunityComment comment) {
        return jpaRepository.save(comment);
    }

    @Override
    public void deleteById(String id) {
        jpaRepository.deleteById(id);
    }
}
