package com.findit.server.infrastructure.persistence.profile;

import com.findit.server.domain.profile.Profile;
import com.findit.server.domain.profile.ProfileRepository;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class ProfileRepositoryAdapter implements ProfileRepository {

    private final ProfileJpaRepository profileJpaRepository;

    @Override
    public Optional<Profile> findById(String id) {
        return profileJpaRepository.findById(id);
    }

    @Override
    public boolean isNicknameKeyTakenByOther(String nicknameKey, String userId) {
        return profileJpaRepository.isNicknameKeyTakenByOther(nicknameKey, userId);
    }

    @Override
    public List<Profile> findAllWithKeywords() {
        return profileJpaRepository.findAllWithKeywords();
    }

    @Override
    public Profile save(Profile profile) {
        return profileJpaRepository.save(profile);
    }

    @Override
    public void deleteById(String id) {
        profileJpaRepository.deleteById(id);
    }
}
