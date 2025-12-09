package com.ec_website.user_core.service;

import com.ec_website.user_core.common.enums.AccountStatusEnum;
import com.ec_website.user_core.common.enums.GenderEnum;
import com.ec_website.user_core.common.enums.RegistrationTypeEnum;
import com.ec_website.user_core.common.enums.UserTypeEnum;
import com.ec_website.user_core.common.util.JwtUtil;
import com.ec_website.user_core.common.util.PasswordUtil;
import com.ec_website.user_core.manager.dto.EnterpriseUserProfileBaseDto;
import com.ec_website.user_core.manager.dto.IndividualUserProfileBaseDto;
import com.ec_website.user_core.manager.dto.UserBaseDto;
import com.ec_website.user_core.persist.eo.EnterpriseRegisterParamEo;
import com.ec_website.user_core.persist.eo.IndividualRegisterParamEo;
import com.ec_website.user_core.persist.eo.LoginParamEo;
import com.ec_website.user_core.persist.eo.SendVerificationCodeParamEo;
import com.ec_website.user_core.service.bto.RegisterEnterpriseUserBto;
import com.ec_website.user_core.service.bto.RegisterIndividualUserBto;
import com.vs.ox.common.exception.ErrorCode;
import com.vs.ox.common.exception.IgnoredException;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * Authentication service handling all authentication business logic
 * Returns DTOs only (not VOs) following TOCO layering principles
 */
@Service
@Slf4j
public class AuthService {

    @Autowired
    private VerificationCodeService verificationCodeService;

    @Autowired
    private UserBaseDtoService userBaseDtoService;

    @Autowired
    private IndividualUserProfileBaseDtoService individualUserProfileBaseDtoService;

    @Autowired
    private EnterpriseUserProfileBaseDtoService enterpriseUserProfileBaseDtoService;

    @Autowired
    private UserBOService userBOService;

    @Autowired
    private PasswordUtil passwordUtil;

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private TokenBlacklistService tokenBlacklistService;

    /**
     * Send verification code
     *
     * @param param Verification code sending parameters
     * @return AuthResultDto
     */
    public AuthResultDto sendVerificationCode(SendVerificationCodeParamEo param) {
        {// Validate contact format based on registration type
            String contactInfo = param.getContactInfo();
            RegistrationTypeEnum registrationType = param.getRegistrationType();

            if (contactInfo == null || contactInfo.trim().isEmpty()) {
                throw new IgnoredException(ErrorCode.WRONG_PARAMETER, "Contact information cannot be empty");
            }

            if (registrationType == RegistrationTypeEnum.EMAIL) {
                if (!contactInfo.contains("@")) {
                    throw new IgnoredException(ErrorCode.WRONG_PARAMETER, "Invalid email format");
                }
            } else if (registrationType == RegistrationTypeEnum.PHONE) {
                if (!contactInfo.matches("\\d{10,15}")) {
                    throw new IgnoredException(ErrorCode.WRONG_PARAMETER, "Invalid phone format");
                }
            }
        }

        {// Check if contact already registered
            UserBaseDto existingUser = null;
            if (param.getRegistrationType() == RegistrationTypeEnum.EMAIL) {
                existingUser = userBaseDtoService.getByEmail(param.getContactInfo());
            } else if (param.getRegistrationType() == RegistrationTypeEnum.PHONE) {
                existingUser = userBaseDtoService.getByPhone(param.getContactInfo());
            }

            if (existingUser != null) {
                throw new IgnoredException(ErrorCode.WRONG_PARAMETER, "Contact information already registered");
            }
        }

        {// Generate and send verification code
            String code = verificationCodeService.generateAndStoreCode(
                    param.getContactInfo(),
                    param.getRegistrationType().name()
            );

            verificationCodeService.sendCode(
                    param.getContactInfo(),
                    code,
                    param.getRegistrationType().name()
            );

            log.info("Verification code sent successfully to {}", param.getContactInfo());
        }

        return AuthResultDto.success("Verification code sent successfully");
    }

    /**
     * Individual user registration
     *
     * @param param Individual registration parameters
     * @return AuthResultDto with user info and token
     */
    public AuthResultDto individualRegister(IndividualRegisterParamEo param) {
        {// Validate required fields
            if (param.getContactInfo() == null || param.getContactInfo().trim().isEmpty()) {
                throw new IgnoredException(ErrorCode.WRONG_PARAMETER, "Contact information cannot be empty");
            }
            if (param.getVerificationCode() == null || param.getVerificationCode().trim().isEmpty()) {
                throw new IgnoredException(ErrorCode.WRONG_PARAMETER, "Verification code cannot be empty");
            }
            if (param.getPassword() == null || param.getPassword().trim().isEmpty()) {
                throw new IgnoredException(ErrorCode.WRONG_PARAMETER, "Password cannot be empty");
            }
            if (param.getName() == null || param.getName().trim().isEmpty()) {
                throw new IgnoredException(ErrorCode.WRONG_PARAMETER, "Name cannot be empty");
            }
        }

        {// Validate verification code
            boolean isValid = verificationCodeService.validateCode(
                    param.getContactInfo(),
                    param.getVerificationCode(),
                    param.getRegistrationType().name()
            );

            if (!isValid) {
                throw new IgnoredException(ErrorCode.WRONG_PARAMETER, "Invalid or expired verification code");
            }
        }

        {// Validate password strength
            if (!passwordUtil.validatePasswordStrength(param.getPassword())) {
                throw new IgnoredException(ErrorCode.WRONG_PARAMETER,
                        "Password must be at least 8 characters and contain both letters and numbers");
            }
        }

        {// Create user via WritePlan
            RegisterIndividualUserBto bto = new RegisterIndividualUserBto();
            bto.setUserType(UserTypeEnum.INDIVIDUAL);
            bto.setAccountStatus(AccountStatusEnum.ACTIVE);
            bto.setPasswordHash(passwordUtil.hashPassword(param.getPassword()));

            if (param.getRegistrationType() == RegistrationTypeEnum.EMAIL) {
                bto.setEmail(param.getContactInfo());
            } else if (param.getRegistrationType() == RegistrationTypeEnum.PHONE) {
                bto.setPhone(param.getContactInfo());
            }

            {// Set individual profile data
                RegisterIndividualUserBto.IndividualUserProfileBto profileBto =
                        new RegisterIndividualUserBto.IndividualUserProfileBto();
                profileBto.setFullName(param.getName());
                if (param.getGender() != null && !param.getGender().trim().isEmpty()) {
                    profileBto.setGender(GenderEnum.valueOf(param.getGender()));
                }
                if (param.getBirthday() != null) {
                    profileBto.setBirthday(param.getBirthday());
                }
                bto.setIndividualUserProfileBto(profileBto);
            }

            Long userId = userBOService.registerIndividualUser(bto);
            log.info("Individual user registered successfully: userId={}", userId);

            {// Generate JWT token
                String token = jwtUtil.generateToken(userId, UserTypeEnum.INDIVIDUAL.name(), null);

                AuthResultDto result = AuthResultDto.success("Registration successful");
                result.setUserId(userId.toString());
                result.setToken(token);
                result.setUserType(UserTypeEnum.INDIVIDUAL.name());
                result.setUserName(param.getName());

                return result;
            }
        }
    }

    /**
     * Enterprise user registration
     *
     * @param param Enterprise registration parameters
     * @return AuthResultDto with user info and token
     */
    public AuthResultDto enterpriseRegister(EnterpriseRegisterParamEo param) {
        {// Validate required fields
            if (param.getEmail() == null || param.getEmail().trim().isEmpty()) {
                throw new IgnoredException(ErrorCode.WRONG_PARAMETER, "Email cannot be empty");
            }
            if (param.getVerificationCode() == null || param.getVerificationCode().trim().isEmpty()) {
                throw new IgnoredException(ErrorCode.WRONG_PARAMETER, "Verification code cannot be empty");
            }
            if (param.getPassword() == null || param.getPassword().trim().isEmpty()) {
                throw new IgnoredException(ErrorCode.WRONG_PARAMETER, "Password cannot be empty");
            }
            if (param.getEnterpriseContactName() == null || param.getEnterpriseContactName().trim().isEmpty()) {
                throw new IgnoredException(ErrorCode.WRONG_PARAMETER, "Contact person name cannot be empty");
            }
        }

        {// Validate verification code
            boolean isValid = verificationCodeService.validateCode(
                    param.getEmail(),
                    param.getVerificationCode(),
                    RegistrationTypeEnum.EMAIL.name()
            );

            if (!isValid) {
                throw new IgnoredException(ErrorCode.WRONG_PARAMETER, "Invalid or expired verification code");
            }
        }

        {// Validate password strength
            if (!passwordUtil.validatePasswordStrength(param.getPassword())) {
                throw new IgnoredException(ErrorCode.WRONG_PARAMETER,
                        "Password must be at least 8 characters and contain both letters and numbers");
            }
        }

        {// Create enterprise user via WritePlan
            RegisterEnterpriseUserBto bto = new RegisterEnterpriseUserBto();
            bto.setUserType(UserTypeEnum.ENTERPRISE);
            bto.setAccountStatus(AccountStatusEnum.PENDING_AUTHENTICATION);
            bto.setEmail(param.getEmail());
            bto.setPasswordHash(passwordUtil.hashPassword(param.getPassword()));

            {// Set enterprise profile data
                RegisterEnterpriseUserBto.EnterpriseUserProfileBto profileBto =
                        new RegisterEnterpriseUserBto.EnterpriseUserProfileBto();
                profileBto.setContactPerson(param.getEnterpriseContactName());
                bto.setEnterpriseUserProfileBto(profileBto);
            }

            Long userId = userBOService.registerEnterpriseUser(bto);
            log.info("Enterprise user registered successfully: userId={}", userId);

            {// Generate JWT token
                String token = jwtUtil.generateToken(userId, UserTypeEnum.ENTERPRISE.name(), false);

                AuthResultDto result = AuthResultDto.success("Registration successful, pending authentication");
                result.setUserId(userId.toString());
                result.setToken(token);
                result.setUserType(UserTypeEnum.ENTERPRISE.name());
                result.setUserName(param.getEnterpriseContactName());

                return result;
            }
        }
    }

    /**
     * User login
     *
     * @param param Login parameters
     * @return AuthResultDto with user info and token
     */
    public AuthResultDto login(LoginParamEo param) {
        {// Validate required fields
            if (param.getLoginIdentifier() == null || param.getLoginIdentifier().trim().isEmpty()) {
                throw new IgnoredException(ErrorCode.WRONG_PARAMETER, "Login identifier cannot be empty");
            }
            if (param.getPassword() == null || param.getPassword().trim().isEmpty()) {
                throw new IgnoredException(ErrorCode.WRONG_PARAMETER, "Password cannot be empty");
            }
        }

        {// Query user by email or phone
            UserBaseDto userDto = null;
            String identifier = param.getLoginIdentifier();

            if (identifier.contains("@")) {
                userDto = userBaseDtoService.getByEmail(identifier);
            } else {
                userDto = userBaseDtoService.getByPhone(identifier);
            }

            if (userDto == null) {
                throw new IgnoredException(ErrorCode.WRONG_PARAMETER, "User not found");
            }

            {// Verify password
                if (!passwordUtil.verifyPassword(param.getPassword(), userDto.getPasswordHash())) {
                    throw new IgnoredException(ErrorCode.WRONG_PARAMETER, "Incorrect password");
                }
            }

            {// Check account status - only block DISABLED accounts
                if (userDto.getAccountStatus() == AccountStatusEnum.DISABLED) {
                    throw new IgnoredException(ErrorCode.WRONG_PARAMETER, "Account has been disabled");
                }

                // REMOVED: No longer block PENDING_AUTHENTICATION enterprise accounts
                // They can now login but with restricted access
            }

            {// Determine enterprise certification status
                Boolean isCertified = null;
                if (userDto.getUserType() == UserTypeEnum.ENTERPRISE) {
                    // Enterprise accounts are certified if status is ACTIVE
                    isCertified = (userDto.getAccountStatus() == AccountStatusEnum.ACTIVE);
                }
                // Individual and Admin users: isCertified remains null

                {// Get user display name
                String userName = "";
                if (userDto.getUserType() == UserTypeEnum.INDIVIDUAL) {
                    IndividualUserProfileBaseDto profile = individualUserProfileBaseDtoService.getByUserId(userDto.getUserId());
                    userName = profile != null ? profile.getFullName() : "";
                } else if (userDto.getUserType() == UserTypeEnum.ENTERPRISE) {
                    EnterpriseUserProfileBaseDto profile = enterpriseUserProfileBaseDtoService.getByUserId(userDto.getUserId());
                    userName = profile != null ? profile.getContactPerson() : "";
                }

                    {// Generate JWT token WITH certification status
                        String token = jwtUtil.generateToken(
                                userDto.getUserId(),
                                userDto.getUserType().name(),
                                isCertified
                        );

                    AuthResultDto result = AuthResultDto.success("Login successful");
                    result.setUserId(userDto.getUserId().toString());
                    result.setToken(token);
                    result.setUserType(userDto.getUserType().name());
                    result.setUserName(userName);

                        log.info("User logged in successfully: userId={}, userType={}, certified={}",
                                userDto.getUserId(), userDto.getUserType(), isCertified);

                    return result;
                }
            }
        }
        }
    }

    /**
     * User logout
     *
     * @param token JWT token to invalidate
     * @return AuthResultDto
     */
    public AuthResultDto logout(String token) {
        if (token != null && !token.trim().isEmpty()) {
            {// Add token to blacklist
                tokenBlacklistService.addToBlacklist(token);
                log.info("User logged out successfully, token blacklisted");
            }
        }

        return AuthResultDto.success("Logout successful");
    }

    /**
     * DTO for authentication results
     * Used within service layer only
     */
    @Data
    public static class AuthResultDto {
        private Boolean success;
        private String message;
        private String userId;
        private String token;
        private String userType;
        private String userName;

        public static AuthResultDto success(String message) {
            AuthResultDto dto = new AuthResultDto();
            dto.setSuccess(true);
            dto.setMessage(message);
            return dto;
        }

        public static AuthResultDto failure(String message) {
            AuthResultDto dto = new AuthResultDto();
            dto.setSuccess(false);
            dto.setMessage(message);
            return dto;
        }
    }
}
