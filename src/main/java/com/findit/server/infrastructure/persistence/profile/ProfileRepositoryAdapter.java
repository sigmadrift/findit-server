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
    public Optional<Profile> findByNickname(String nickname) {
        return profileJpaRepository.findByNickname(nickname);
    }

    @Override
    public List<Profile> findAllWithKeywords() {
        return profileJpaRepository.findAllWithKeywords();
    }

    @Override
    public boolean existsByNickname(String nickname) {
        return profileJpaRepository.existsByNickname(nickname);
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
