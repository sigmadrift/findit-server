package com.findit.server.domain.user;

import java.util.Optional;

public interface UserIdentityRepository {

    Optional<UserIdentity> findById(UserIdentity.Key key);

    UserIdentity save(UserIdentity identity);
}
