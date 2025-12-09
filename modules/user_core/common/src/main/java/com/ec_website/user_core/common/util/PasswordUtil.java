package com.ec_website.user_core.common.util;

import org.mindrot.jbcrypt.BCrypt;
import org.springframework.stereotype.Component;

/**
 * Password utility for hashing and verification using BCrypt
 */
@Component
public class PasswordUtil {

    /**
     * Hash a plain password using BCrypt
     *
     * @param plainPassword Plain text password
     * @return BCrypt hashed password
     */
    public String hashPassword(String plainPassword) {
        if (plainPassword == null || plainPassword.trim().isEmpty()) {
            throw new IllegalArgumentException("Password cannot be null or empty");
        }
        return BCrypt.hashpw(plainPassword, BCrypt.gensalt());
    }

    /**
     * Verify a plain password against a hashed password
     *
     * @param plainPassword Plain text password
     * @param hashedPassword BCrypt hashed password
     * @return true if passwords match, false otherwise
     */
    public boolean verifyPassword(String plainPassword, String hashedPassword) {
        if (plainPassword == null || hashedPassword == null) {
            return false;
        }
        try {
            return BCrypt.checkpw(plainPassword, hashedPassword);
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Validate password strength requirements:
     * - Minimum 8 characters
     * - Contains at least one letter
     * - Contains at least one number
     *
     * @param password Password to validate
     * @return true if password meets requirements, false otherwise
     */
    public boolean validatePasswordStrength(String password) {
        if (password == null || password.length() < 8) {
            return false;
        }

        boolean hasLetter = password.matches(".*[a-zA-Z].*");
        boolean hasDigit = password.matches(".*\\d.*");

        return hasLetter && hasDigit;
    }
}
