package com.findit.server.infrastructure.persistence.profile;

import com.findit.server.domain.profile.Profile;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface ProfileJpaRepository extends JpaRepository<Profile, String> {

    @Query("SELECT COUNT(p) > 0 FROM Profile p WHERE p.nicknameKey = :key AND (:userId IS NULL OR p.id <> :userId)")
    boolean isNicknameKeyTakenByOther(@Param("key") String nicknameKey, @Param("userId") String userId);

    @Query("SELECT p FROM Profile p WHERE p.keywords IS NOT NULL AND TRIM(p.keywords) <> ''")
    List<Profile> findAllWithKeywords();
}
