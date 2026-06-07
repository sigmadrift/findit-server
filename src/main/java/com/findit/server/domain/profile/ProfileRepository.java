package com.findit.server.domain.profile;

import java.util.List;
import java.util.Optional;

public interface ProfileRepository {

    Optional<Profile> findById(String id);

    Optional<Profile> findByNickname(String nickname);

    /** 관심 키워드가 비어있지 않은 모든 프로필(알림 매칭용). */
    List<Profile> findAllWithKeywords();

    boolean existsByNickname(String nickname);

    Profile save(Profile profile);

    void deleteById(String id);
}
