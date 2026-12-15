package com.aitaskmanager.adapters.in.rest.analytics;

import com.aitaskmanager.application.analytics.AnalyticsService;
import com.aitaskmanager.application.analytics.AnalyticsService.AnalyticsSummary;
import com.aitaskmanager.application.auth.AuthenticationService;
import com.aitaskmanager.bootstrap.security.CurrentUserProvider;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Owner-scoped REST endpoint for productivity analytics over a selectable date range.
 */
@RestController
@RequestMapping("/api/v1/analytics")
public class AnalyticsController {

    private final AnalyticsService analyticsService;
    private final AuthenticationService authenticationService;
    private final CurrentUserProvider currentUserProvider;

    public AnalyticsController(
            AnalyticsService analyticsService,
            AuthenticationService authenticationService,
            CurrentUserProvider currentUserProvider) {
        this.analyticsService = analyticsService;
        this.authenticationService = authenticationService;
        this.currentUserProvider = currentUserProvider;
    }

    @GetMapping("/summary")
    public ResponseEntity<AnalyticsSummary> getSummary(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String timeZone) {
        UUID ownerId = currentUserProvider.requireUserId();
        String effectiveZone = (timeZone == null || timeZone.isBlank())
                ? authenticationService.getCurrentUser(ownerId).timeZone()
                : timeZone;
        return ResponseEntity.ok(analyticsService.summarize(ownerId, from, to, effectiveZone));
    }
}
