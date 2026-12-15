package com.aitaskmanager.bootstrap.security;

import java.util.UUID;

/**
 * Authenticated user principal derived exclusively from a validated JWT.
 */
public record AuthenticatedUser(UUID userId, boolean emailVerified) {
}
