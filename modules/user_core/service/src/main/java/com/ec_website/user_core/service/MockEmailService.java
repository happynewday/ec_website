package com.ec_website.user_core.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Mock Email service for development
 * In production, replace with actual email provider integration
 */
@Service
@Slf4j
public class MockEmailService {

    /**
     * Send email verification code (mock implementation)
     *
     * @param email Email address
     * @param code Verification code
     */
    public void sendEmail(String email, String code) {
        {// Log to console for development
            log.info("===========================================");
            log.info("MOCK EMAIL SERVICE");
            log.info("To: {}", email);
            log.info("Subject: Verification Code");
            log.info("Body: Your verification code is: {}", code);
            log.info("This code will expire in 5 minutes.");
            log.info("===========================================");
        }

        // TODO: In production, integrate with actual email provider
        // Example: SendGrid, AWS SES, Aliyun DirectMail, etc.
    }
}
