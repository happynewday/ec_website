package com.ec_website.user_core.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.util.concurrent.TimeUnit;

/**
 * Verification code service for generation, storage, and validation
 */
@Service
@Slf4j
public class VerificationCodeService {

    private static final String VERIFICATION_CODE_PREFIX = "verification_code:";
    private static final int CODE_LENGTH = 6;
    private static final int CODE_EXPIRATION_MINUTES = 5;
    private static final SecureRandom RANDOM = new SecureRandom();

    @Autowired
    private StringRedisTemplate redisTemplate;

    @Autowired
    private MockSmsService mockSmsService;

    @Autowired
    private MockEmailService mockEmailService;

    /**
     * Generate a random 6-digit verification code
     *
     * @return 6-digit verification code
     */
    public String generateCode() {
        int code = RANDOM.nextInt(900000) + 100000;
        return String.valueOf(code);
    }

    /**
     * Generate and store verification code in Redis
     *
     * @param contactInfo Contact information (phone or email)
     * @param type Registration type (PHONE or EMAIL)
     * @return Generated verification code
     */
    public String generateAndStoreCode(String contactInfo, String type) {
        String code = generateCode();
        String key = buildKey(type, contactInfo);

        {// Store code in Redis with 5-minute expiration
            redisTemplate.opsForValue().set(key, code, CODE_EXPIRATION_MINUTES, TimeUnit.MINUTES);
            log.info("Verification code generated and stored for {}: {}, key: {}", type, contactInfo, key);
        }

        return code;
    }

    /**
     * Send verification code via SMS or Email
     *
     * @param contactInfo Contact information (phone or email)
     * @param code Verification code
     * @param type Registration type (PHONE or EMAIL)
     */
    public void sendCode(String contactInfo, String code, String type) {
        if ("PHONE".equals(type)) {
            mockSmsService.sendSms(contactInfo, code);
        } else if ("EMAIL".equals(type)) {
            mockEmailService.sendEmail(contactInfo, code);
        }
    }

    /**
     * Validate verification code
     *
     * @param contactInfo Contact information (phone or email)
     * @param code Code to validate
     * @param type Registration type (PHONE or EMAIL)
     * @return true if code is valid, false otherwise
     */
    public boolean validateCode(String contactInfo, String code, String type) {
        String key = buildKey(type, contactInfo);
        String storedCode = redisTemplate.opsForValue().get(key);

        if (storedCode == null) {
            log.warn("Verification code not found or expired for {}: {}", type, contactInfo);
            return false;
        }

        boolean isValid = storedCode.equals(code);
        if (isValid) {
            {// Delete used code
                redisTemplate.delete(key);
                log.info("Verification code validated and deleted for {}: {}", type, contactInfo);
            }
        } else {
            log.warn("Invalid verification code for {}: {}", type, contactInfo);
        }

        return isValid;
    }

    /**
     * Build Redis key for verification code
     *
     * @param type Registration type
     * @param contactInfo Contact information
     * @return Redis key
     */
    private String buildKey(String type, String contactInfo) {
        return VERIFICATION_CODE_PREFIX + type + ":" + contactInfo;
    }
}
