package com.ec_website.user_core.service;

import com.ec_website.user_core.common.util.JwtUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

/**
 * Token blacklist service for logout functionality
 */
@Service
@Slf4j
public class TokenBlacklistService {

    private static final String BLACKLIST_PREFIX = "token_blacklist:";

    @Autowired
    private StringRedisTemplate redisTemplate;

    @Autowired
    private JwtUtil jwtUtil;

    /**
     * Add token to blacklist
     *
     * @param token JWT token to blacklist
     */
    public void addToBlacklist(String token) {
        if (token == null || token.trim().isEmpty()) {
            return;
        }

        String key = BLACKLIST_PREFIX + token;
        long expirationSeconds = jwtUtil.getExpirationSeconds();

        {// Store in Redis with TTL equal to token expiration time
            redisTemplate.opsForValue().set(key, "1", expirationSeconds, TimeUnit.SECONDS);
            log.info("Token added to blacklist, will expire in {} seconds", expirationSeconds);
        }
    }

    /**
     * Check if token is blacklisted
     *
     * @param token JWT token to check
     * @return true if token is blacklisted, false otherwise
     */
    public boolean isBlacklisted(String token) {
        if (token == null || token.trim().isEmpty()) {
            return false;
        }

        String key = BLACKLIST_PREFIX + token;
        Boolean exists = redisTemplate.hasKey(key);
        return exists != null && exists;
    }
}
