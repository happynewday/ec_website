package com.ec_website.user_core.entrance.web.filter;

import com.ec_website.common.context.UserContext;
import com.ec_website.user_core.common.enums.UserTypeEnum;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;

/**
 * Filter to restrict access for uncertified enterprise accounts
 * Only allows submission of enterprise certification for uncertified enterprise users
 */
@Component
@Order(2)
@Slf4j
public class EnterpriseCertificationFilter extends OncePerRequestFilter {

    /**
     * URLs that uncertified enterprise accounts are allowed to access
     */
    private static final List<String> UNCERTIFIED_ALLOWED_URLS = Arrays.asList(
            "/api/auth/submit-enterprise-authentication",
            "/api/auth/logout",
            // Public URLs (already handled by AuthFilter, but listed for clarity)
            "/api/auth/send-verification-code",
            "/api/auth/individual-register",
            "/api/auth/enterprise-register",
            "/api/auth/login"
    );

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        String requestUri = request.getRequestURI();

        {// Check if user is authenticated
            if (!UserContext.isAuthenticated()) {
                // Not authenticated - let AuthFilter handle it
                filterChain.doFilter(request, response);
                return;
            }
        }

        {// Check if user is enterprise type
            String userType = UserContext.getCurrentUserType();
            if (!UserTypeEnum.ENTERPRISE.name().equals(userType)) {
                // Not enterprise user - no restriction
                filterChain.doFilter(request, response);
                return;
            }
        }

        {// Check enterprise certification status
            Boolean isCertified = UserContext.isEnterpriseCertified();
            
            if (isCertified == null || isCertified) {
                // Certified enterprise or status unknown - allow all access
                filterChain.doFilter(request, response);
                return;
            }

            // Uncertified enterprise account - check if accessing allowed URL
            if (!isUrlAllowedForUncertified(requestUri)) {
                log.warn("Uncertified enterprise account attempted to access restricted URL: userId={}, uri={}",
                        UserContext.getCurrentUserId(), requestUri);
                response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                response.setContentType("application/json;charset=UTF-8");
                response.getWriter().write(
                    "{\"code\":403,\"message\":\"Access denied: Enterprise account not certified. Please submit enterprise certification first.\"}"
                );
                return;
            }
        }

        filterChain.doFilter(request, response);
    }

    /**
     * Check if URL is allowed for uncertified enterprise accounts
     */
    private boolean isUrlAllowedForUncertified(String requestUri) {
        return UNCERTIFIED_ALLOWED_URLS.stream()
                .anyMatch(requestUri::startsWith);
    }
}
