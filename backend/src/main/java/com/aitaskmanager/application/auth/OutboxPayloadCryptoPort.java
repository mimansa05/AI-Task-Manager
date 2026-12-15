package com.aitaskmanager.application.auth;

public interface OutboxPayloadCryptoPort {

    byte[] encrypt(String plaintext);

    String decrypt(byte[] ciphertext);
}
