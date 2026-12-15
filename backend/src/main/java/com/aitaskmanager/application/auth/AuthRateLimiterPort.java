package com.aitaskmanager.application.auth;

public interface AuthRateLimiterPort {

    void checkLoginAllowed(String key);

    void recordLoginFailure(String key);

    void clearLoginFailures(String key);

    void checkResetAllowed(String key);
}
