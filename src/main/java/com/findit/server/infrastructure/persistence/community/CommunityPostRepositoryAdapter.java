package com.findit.server.infrastructure.persistence.community;

import com.findit.server.domain.community.CommunityPost;
import com.findit.server.domain.community.CommunityPostRepository;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;

@Repository
@RequiredArgsConstructor
public class CommunityPostRepositoryAdapter implements CommunityPostRepository {

    private final CommunityPostJpaRepository communityPostJpaRepository;

    @Override
    public Optional<CommunityPost> findById(String id) {
        return communityPostJpaRepository.findById(id);
    }

    @Override
    public void lock(String id) {
        communityPostJpaRepository.lockById(id);
    }

    @Override
    public List<CommunityPost> findRecent(Pageable pageable) {
        return communityPostJpaRepository.findByHiddenAtIsNullOrderByCreatedAtDesc(pageable);
    }

    @Override
    public List<CommunityPost> search(String keyword, Pageable pageable) {
        return communityPostJpaRepository.search(keyword, pageable);
    }

    @Override
    public Page<CommunityPost> findPage(String tag, Pageable pageable) {
        return StringUtils.hasText(tag)
            ? communityPostJpaRepository.findByTagAndHiddenAtIsNull(tag.trim(), pageable)
            : communityPostJpaRepository.findByHiddenAtIsNull(pageable);
    }

    @Override
    public Page<CommunityPost> findByAuthor(String authorId, Pageable pageable) {
        return communityPostJpaRepository.findByAuthorId(authorId, pageable);
    }

    @Override
    public CommunityPost save(CommunityPost post) {
        return communityPostJpaRepository.saveAndFlush(post);
    }

    @Override
    public void deleteById(String id) {
        communityPostJpaRepository.deleteById(id);
    }
}
