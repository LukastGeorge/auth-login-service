package com.authserver.user;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Chỉ dùng trong gói user; gói khác đi qua {@link UserService} (ADR 0006). */
interface UserRepository extends JpaRepository<User, UUID> {

  Optional<User> findByEmail(String email);
}
