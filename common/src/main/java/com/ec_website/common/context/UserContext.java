package com.ec_website.common.context;

/**
 * Thread-local storage for current user information
 */
public class UserContext {

    private static final ThreadLocal<UserInfo> CONTEXT = new ThreadLocal<>();

    /**
     * Set current user information
     *
     * @param userId User ID
     * @param userType User type
     */
    public static void setCurrentUser(Long userId, String userType) {
        setCurrentUser(userId, userType, null);
    }

    /**
     * Set current user information with certification status
     *
     * @param userId User ID
     * @param userType User type
     * @param isCertified Certification status (null for individual/admin, true/false for enterprise)
     */
    public static void setCurrentUser(Long userId, String userType, Boolean isCertified) {
        UserInfo userInfo = new UserInfo();
        userInfo.setUserId(userId);
        userInfo.setUserType(userType);
        userInfo.setIsCertified(isCertified);
        CONTEXT.set(userInfo);
    }

    /**
     * Get current user ID
     *
     * @return User ID or null if not set
     */
    public static Long getCurrentUserId() {
        UserInfo userInfo = CONTEXT.get();
        return userInfo != null ? userInfo.getUserId() : null;
    }

    /**
     * Get current user type
     *
     * @return User type or null if not set
     */
    public static String getCurrentUserType() {
        UserInfo userInfo = CONTEXT.get();
        return userInfo != null ? userInfo.getUserType() : null;
    }

    /**
     * Check if current user is a certified enterprise account
     *
     * @return Certification status (null for individual/admin, true/false for enterprise)
     */
    public static Boolean isEnterpriseCertified() {
        UserInfo userInfo = CONTEXT.get();
        return userInfo != null ? userInfo.getIsCertified() : null;
    }

    /**
     * Clear current user context
     */
    public static void clear() {
        CONTEXT.remove();
    }

    /**
     * Check if user is authenticated
     *
     * @return true if user is authenticated, false otherwise
     */
    public static boolean isAuthenticated() {
        return getCurrentUserId() != null;
    }

    /**
     * Inner class to hold user information
     */
    private static class UserInfo {
        private Long userId;
        private String userType;
        private Boolean isCertified;

        public Long getUserId() {
            return userId;
        }

        public void setUserId(Long userId) {
            this.userId = userId;
        }

        public String getUserType() {
            return userType;
        }

        public void setUserType(String userType) {
            this.userType = userType;
        }

        public Boolean getIsCertified() {
            return isCertified;
        }

        public void setIsCertified(Boolean isCertified) {
            this.isCertified = isCertified;
        }
    }
}
