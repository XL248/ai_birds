package com.eco.bird.auth.application;

import com.eco.bird.auth.domain.EmailPurpose;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

public final class EmailCodeHasher {
    private EmailCodeHasher() {
    }

    public static String hash(String email, EmailPurpose purpose, String code) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            String value = email.strip().toLowerCase() + "|" + purpose.name() + "|" + code.strip();
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }
}
