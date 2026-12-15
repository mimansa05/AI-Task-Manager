package com.aitaskmanager.adapters.in.rest.user;

import com.aitaskmanager.adapters.in.rest.auth.AuthController.UserProfileResponse;
import com.aitaskmanager.application.auth.AuthenticationService;
import com.aitaskmanager.bootstrap.security.CurrentUserProvider;
import com.aitaskmanager.domain.auth.User;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Authenticated current-user profile endpoints.
 */
@RestController
@RequestMapping("/api/v1/users/me")
public class UserController {

    private final AuthenticationService authenticationService;
    private final CurrentUserProvider currentUserProvider;

    public UserController(
            AuthenticationService authenticationService,
            CurrentUserProvider currentUserProvider) {
        this.authenticationService = authenticationService;
        this.currentUserProvider = currentUserProvider;
    }

    @GetMapping
    public ResponseEntity<UserProfileResponse> getMe() {
        UUID userId = currentUserProvider.requireUserId();
        User user = authenticationService.getCurrentUser(userId);
        return ResponseEntity.ok(toResponse(user));
    }

    @PatchMapping
    @Transactional
    public ResponseEntity<UserProfileResponse> updateMe(@Valid @RequestBody UpdateUserProfileRequest request) {
        UUID userId = currentUserProvider.requireUserId();
        User updated = authenticationService.updateTimeZone(userId, request.timeZone());
        return ResponseEntity.ok(toResponse(updated));
    }

    private UserProfileResponse toResponse(User user) {
        return new UserProfileResponse(user.id(), user.email(), user.timeZone(), user.emailVerifiedAt());
    }

    public record UpdateUserProfileRequest(@NotBlank @Size(max = 64) String timeZone) {
    }
}
