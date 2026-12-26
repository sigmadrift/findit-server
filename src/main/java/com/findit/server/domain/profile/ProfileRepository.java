package com.findit.server.domain.profile;

import java.util.List;
import java.util.Optional;

public interface ProfileRepository {

    Optional<Profile> findById(String id);

    /** userId 가 아닌 사용자가 이 닉네임 키를 쓰고 있는지. userId 가 null 이면 누구든. */
    boolean isNicknameKeyTakenByOther(String nicknameKey, String userId);

    /** 관심 키워드가 비어있지 않은 모든 프로필(알림 매칭용). */
    List<Profile> findAllWithKeywords();

    Profile save(Profile profile);

    void deleteById(String id);
}
