package com.authserver.token;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface OneTimeTokenRepository extends JpaRepository<OneTimeToken, UUID> {}
