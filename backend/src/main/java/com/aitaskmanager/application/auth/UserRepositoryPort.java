package com.aitaskmanager.application.auth;

import com.aitaskmanager.domain.auth.User;
import java.util.Optional;
import java.util.UUID;

public interface UserRepositoryPort {

    Optional<User> findById(UUID id);

    Optional<User> findByEmailNormalized(String emailNormalized);

    User save(User user);
}
