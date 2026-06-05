package com.findit.server.domain.profile;

import java.util.Optional;

public interface ProfileRepository {

    Optional<Profile> findById(String id);

    Optional<Profile> findByNickname(String nickname);

    boolean existsByNickname(String nickname);

    Profile save(Profile profile);

    void deleteById(String id);
}
