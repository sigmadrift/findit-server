package com.findit.server.infrastructure.persistence.profile;

import com.findit.server.domain.profile.Profile;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ProfileJpaRepository extends JpaRepository<Profile, String> {

    Optional<Profile> findByNickname(String nickname);

    boolean existsByNickname(String nickname);
}
