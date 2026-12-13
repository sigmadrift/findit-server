package com.findit.server.infrastructure.persistence.user;

import com.findit.server.domain.user.UserIdentity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface UserIdentityJpaRepository extends JpaRepository<UserIdentity, UserIdentity.Key> {
}
