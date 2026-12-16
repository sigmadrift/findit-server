package com.findit.server.domain.profile;

import java.util.List;
import java.util.Optional;

public interface ProfileRepository {

    Optional<Profile> findById(String id);

    /** 같은 닉네임의 프로필 전부. 닉네임에 유일 제약이 없어 여럿일 수 있다. */
    List<Profile> findAllByNickname(String nickname);

    /** 관심 키워드가 비어있지 않은 모든 프로필(알림 매칭용). */
    List<Profile> findAllWithKeywords();

    Profile save(Profile profile);

    void deleteById(String id);
}
