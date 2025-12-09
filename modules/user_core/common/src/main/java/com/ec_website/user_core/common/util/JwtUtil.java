package com.ec_website.user_core.common.util;

import cn.hutool.jwt.JWT;
import cn.hutool.jwt.JWTUtil;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Date;
import java.util.HashMap;
import java.util.Map;

/**
 * JWT token utility for generation and validation
 */
@Component
public class JwtUtil {

    @Value("${jwt.secret.key:ec_website_default_secret_key_12345678}")
    private String secretKey;

    @Value("${jwt.expiration.hours:24}")
    private int expirationHours;

    /**
     * Generate JWT token for user
     *
     * @param userId User ID
     * @param userType User type (INDIVIDUAL/ENTERPRISE/ADMIN)
     * @return JWT token string
     */
    public String generateToken(Long userId, String userType) {
        return generateToken(userId, userType, null);
    }

    /**
     * Generate JWT token for user with certification status
     *
     * @param userId User ID
     * @param userType User type (INDIVIDUAL/ENTERPRISE/ADMIN)
     * @param isCertified Certification status (null for individual/admin, true/false for enterprise)
     * @return JWT token string
     */
    public String generateToken(Long userId, String userType, Boolean isCertified) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("userId", userId.toString());
        payload.put("userType", userType);
        if (isCertified != null) {
            payload.put("isCertified", isCertified);
        }
        payload.put("iat", System.currentTimeMillis() / 1000);
        payload.put("exp", (System.currentTimeMillis() / 1000) + (expirationHours * 3600));

        return JWTUtil.createToken(payload, secretKey.getBytes());
    }

    /**
     * Validate JWT token
     *
     * @param token JWT token string
     * @return true if token is valid, false otherwise
     */
    public boolean validateToken(String token) {
        if (token == null || token.trim().isEmpty()) {
            return false;
        }
        try {
            JWT jwt = JWT.of(token);
            boolean verified = jwt.setKey(secretKey.getBytes()).setSigner("HS256", secretKey.getBytes()).verify();
            if (!verified) {
                return false;
            }

            // Check expiration
            Object expObj = jwt.getPayload("exp");
            if (expObj != null) {
                long exp = Long.parseLong(expObj.toString());
                long now = System.currentTimeMillis() / 1000;
                return now < exp;
            }
            return false;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Extract user ID from JWT token
     *
     * @param token JWT token string
     * @return User ID or null if token is invalid
     */
    public Long getUserIdFromToken(String token) {
        if (token == null || token.trim().isEmpty()) {
            return null;
        }
        try {
            JWT jwt = JWT.of(token);
            Object userIdObj = jwt.getPayload("userId");
            if (userIdObj != null) {
                return Long.parseLong(userIdObj.toString());
            }
            return null;
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * Extract user type from JWT token
     *
     * @param token JWT token string
     * @return User type or null if token is invalid
     */
    public String getUserTypeFromToken(String token) {
        if (token == null || token.trim().isEmpty()) {
            return null;
        }
        try {
            JWT jwt = JWT.of(token);
            Object userTypeObj = jwt.getPayload("userType");
            return userTypeObj != null ? userTypeObj.toString() : null;
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * Extract certification status from JWT token
     *
     * @param token JWT token string
     * @return Certification status or null if not present or token is invalid
     */
    public Boolean getIsCertifiedFromToken(String token) {
        if (token == null || token.trim().isEmpty()) {
            return null;
        }
        try {
            JWT jwt = JWT.of(token);
            Object isCertifiedObj = jwt.getPayload("isCertified");
            return isCertifiedObj != null ? Boolean.parseBoolean(isCertifiedObj.toString()) : null;
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * Get token expiration time in seconds
     *
     * @return Expiration time in seconds
     */
    public long getExpirationSeconds() {
        return expirationHours * 3600L;
    }
}
