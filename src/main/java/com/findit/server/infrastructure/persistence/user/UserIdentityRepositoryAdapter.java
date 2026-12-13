package com.findit.server.infrastructure.persistence.user;

import com.findit.server.domain.user.UserIdentity;
import com.findit.server.domain.user.UserIdentityRepository;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class UserIdentityRepositoryAdapter implements UserIdentityRepository {

    private final UserIdentityJpaRepository jpaRepository;

    @Override
    public Optional<UserIdentity> findById(UserIdentity.Key key) {
        return jpaRepository.findById(key);
    }

    @Override
    public UserIdentity save(UserIdentity identity) {
        return jpaRepository.save(identity);
    }
}
