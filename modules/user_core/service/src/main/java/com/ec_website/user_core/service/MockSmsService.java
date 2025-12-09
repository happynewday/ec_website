package com.ec_website.user_core.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Mock SMS service for development
 * In production, replace with actual SMS provider integration
 */
@Service
@Slf4j
public class MockSmsService {

    /**
     * Send SMS verification code (mock implementation)
     *
     * @param phone Phone number
     * @param code Verification code
     */
    public void sendSms(String phone, String code) {
        {// Log to console for development
            log.info("===========================================");
            log.info("MOCK SMS SERVICE");
            log.info("To: {}", phone);
            log.info("Message: Your verification code is: {}", code);
            log.info("This code will expire in 5 minutes.");
            log.info("===========================================");
        }

        // TODO: In production, integrate with actual SMS provider
        // Example: Aliyun SMS, Twilio, etc.
    }
}
