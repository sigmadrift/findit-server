package com.findit.server.domain.community;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;

public interface CommunityPostRepository {

    Optional<CommunityPost> findById(String id);

    List<CommunityPost> findRecent(Pageable pageable);

    List<CommunityPost> search(String keyword, Pageable pageable);

    CommunityPost save(CommunityPost post);

    void deleteById(String id);
}
