package com.aitaskmanager.bootstrap.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URI;
import java.util.List;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Enforces same-origin checks on cookie-authenticated refresh and logout POST endpoints.
 */
public class SameOriginCsrfFilter extends OncePerRequestFilter {

    private static final Set<String> COOKIE_PROTECTED_PATHS = Set.of(
            "/api/v1/auth/refresh",
            "/api/v1/auth/logout");

    private final List<String> allowedOrigins;
    private final ProblemDetailWriter problemDetailWriter;

    public SameOriginCsrfFilter(List<String> allowedOrigins, ProblemDetailWriter problemDetailWriter) {
        this.allowedOrigins = allowedOrigins == null ? List.of() : List.copyOf(allowedOrigins);
        this.problemDetailWriter = problemDetailWriter;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !"POST".equalsIgnoreCase(request.getMethod())
                || !COOKIE_PROTECTED_PATHS.contains(request.getRequestURI());
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        String origin = request.getHeader("Origin");
        String referer = request.getHeader("Referer");

        if (origin != null && !isAllowedOrigin(origin, request)) {
            problemDetailWriter.write(
                    request,
                    response,
                    HttpStatus.FORBIDDEN,
                    "ORIGIN_FORBIDDEN",
                    "Forbidden",
                    "Cross-origin cookie request is not permitted.");
            return;
        }

        if (origin == null && referer != null && !isAllowedReferer(referer, request)) {
            problemDetailWriter.write(
                    request,
                    response,
                    HttpStatus.FORBIDDEN,
                    "ORIGIN_FORBIDDEN",
                    "Forbidden",
                    "Cross-origin cookie request is not permitted.");
            return;
        }

        String secFetchSite = request.getHeader("Sec-Fetch-Site");
        if (secFetchSite != null
                && !"same-origin".equalsIgnoreCase(secFetchSite)
                && !"same-site".equalsIgnoreCase(secFetchSite)
                && !"none".equalsIgnoreCase(secFetchSite)) {
            problemDetailWriter.write(
                    request,
                    response,
                    HttpStatus.FORBIDDEN,
                    "ORIGIN_FORBIDDEN",
                    "Forbidden",
                    "Cross-site cookie request is not permitted.");
            return;
        }

        filterChain.doFilter(request, response);
    }

    private boolean isAllowedReferer(String referer, HttpServletRequest request) {
        try {
            URI uri = URI.create(referer);
            if (uri.getScheme() == null || uri.getHost() == null) {
                return false;
            }
            String extracted = uri.getPort() > 0
                    ? uri.getScheme() + "://" + uri.getHost() + ":" + uri.getPort()
                    : uri.getScheme() + "://" + uri.getHost();
            return isAllowedOrigin(extracted, request);
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    private boolean isAllowedOrigin(String candidateOrigin, HttpServletRequest request) {
        if (allowedOrigins.contains(candidateOrigin)) {
            return true;
        }
        String serverOrigin = buildRequestOrigin(request);
        return candidateOrigin.equalsIgnoreCase(serverOrigin);
    }

    private String buildRequestOrigin(HttpServletRequest request) {
        String scheme = request.getScheme();
        String host = request.getServerName();
        int port = request.getServerPort();
        boolean standardPort = ("http".equalsIgnoreCase(scheme) && port == 80)
                || ("https".equalsIgnoreCase(scheme) && port == 443);
        return standardPort ? scheme + "://" + host : scheme + "://" + host + ":" + port;
    }
}
