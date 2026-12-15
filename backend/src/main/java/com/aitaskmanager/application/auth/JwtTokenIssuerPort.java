package com.aitaskmanager.application.auth;

import java.time.Duration;
import java.util.UUID;

public interface JwtTokenIssuerPort {

    String issueAccessToken(UUID userId, boolean emailVerified, Duration ttl);
}
