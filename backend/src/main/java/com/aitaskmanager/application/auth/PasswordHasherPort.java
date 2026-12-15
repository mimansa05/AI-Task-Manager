package com.aitaskmanager.application.auth;

public interface PasswordHasherPort {

    String hash(String rawPassword);

    boolean matches(String rawPassword, String encodedHash);
}
