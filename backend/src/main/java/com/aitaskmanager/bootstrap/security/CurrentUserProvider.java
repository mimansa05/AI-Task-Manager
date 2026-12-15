package com.aitaskmanager.bootstrap.security;

import com.aitaskmanager.domain.common.DomainException;
import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * Resolves the authenticated owner's UUID solely from the validated security context.
 */
@Component
public class CurrentUserProvider {

    public UUID requireUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            throw DomainException.unauthorized("AUTHENTICATION_REQUIRED", "Authentication is required.");
        }
        Object principal = authentication.getPrincipal();
        if (principal instanceof AuthenticatedUser user && user.emailVerified()) {
            return user.userId();
        }
        throw DomainException.unauthorized("INVALID_PRINCIPAL", "Valid authenticated user is required.");
    }
}
