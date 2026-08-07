package com.familyos.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Constant-time owner-password check shared by login and sensitive actions
 * such as full data deletion.
 */
@Component
public class OwnerPasswordChecker {

    private final String ownerPassword;

    public OwnerPasswordChecker(@Value("${familyos.owner-password}") String ownerPassword) {
        this.ownerPassword = ownerPassword;
    }

    public boolean matches(String candidate) {
        if (candidate == null) {
            return false;
        }
        return MessageDigest.isEqual(
                ownerPassword.getBytes(StandardCharsets.UTF_8),
                candidate.getBytes(StandardCharsets.UTF_8));
    }
}
