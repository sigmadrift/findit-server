package com.findit.server.infrastructure.persistence.profile;

import com.findit.server.domain.profile.Profile;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

@Repository
public interface ProfileJpaRepository extends JpaRepository<Profile, String> {

    Optional<Profile> findByNickname(String nickname);

    boolean existsByNickname(String nickname);

    @Query("SELECT p FROM Profile p WHERE p.keywords IS NOT NULL AND TRIM(p.keywords) <> ''")
    List<Profile> findAllWithKeywords();
}
