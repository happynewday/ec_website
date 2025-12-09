package com.ec_website.user_core.entrance.web.filter;

import com.ec_website.common.context.UserContext;
import com.ec_website.user_core.common.util.JwtUtil;
import com.ec_website.user_core.service.TokenBlacklistService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;

/**
 * Authentication filter for JWT token validation
 */
@Component
@org.springframework.core.annotation.Order(1)
@Slf4j
public class AuthFilter extends OncePerRequestFilter {

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private TokenBlacklistService tokenBlacklistService;

    private static final List<String> PUBLIC_URLS = Arrays.asList(
            "/api/auth/send-verification-code",
            "/api/auth/individual-register",
            "/api/auth/enterprise-register",
            "/api/auth/login"
    );

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        
        String requestUri = request.getRequestURI();

        {// Skip authentication for public URLs
            if (isPublicUrl(requestUri)) {
                filterChain.doFilter(request, response);
                return;
            }
        }

        try {
            {// Extract token from Authorization header
                String authHeader = request.getHeader("Authorization");
                if (authHeader == null || !authHeader.startsWith("Bearer ")) {
                    log.warn("Missing or invalid Authorization header for request: {}", requestUri);
                    response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                    response.setContentType("application/json;charset=UTF-8");
                    response.getWriter().write("{\"code\":401,\"message\":\"Unauthorized: Missing or invalid token\"}");
                    return;
                }

                String token = authHeader.substring(7);

                {// Check if token is blacklisted
                    if (tokenBlacklistService.isBlacklisted(token)) {
                        log.warn("Token is blacklisted for request: {}", requestUri);
                        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                        response.setContentType("application/json;charset=UTF-8");
                        response.getWriter().write("{\"code\":401,\"message\":\"Unauthorized: Token has been revoked\"}");
                        return;
                    }
                }

                {// Validate token
                    if (!jwtUtil.validateToken(token)) {
                        log.warn("Invalid or expired token for request: {}", requestUri);
                        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                        response.setContentType("application/json;charset=UTF-8");
                        response.getWriter().write("{\"code\":401,\"message\":\"Unauthorized: Invalid or expired token\"}");
                        return;
                    }
                }

                {// Extract user information and set to UserContext
                    Long userId = jwtUtil.getUserIdFromToken(token);
                    String userType = jwtUtil.getUserTypeFromToken(token);
                    Boolean isCertified = jwtUtil.getIsCertifiedFromToken(token);

                    if (userId == null) {
                        log.warn("Unable to extract user ID from token for request: {}", requestUri);
                        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                        response.setContentType("application/json;charset=UTF-8");
                        response.getWriter().write("{\"code\":401,\"message\":\"Unauthorized: Invalid token payload\"}");
                        return;
                    }

                    UserContext.setCurrentUser(userId, userType, isCertified);
                    log.debug("User authenticated: userId={}, userType={}, certified={}", userId, userType, isCertified);
                }
            }

            filterChain.doFilter(request, response);
        } finally {
            {// Clear UserContext after request
                UserContext.clear();
            }
        }
    }

    /**
     * Check if URL is public (no authentication required)
     *
     * @param requestUri Request URI
     * @return true if URL is public, false otherwise
     */
    private boolean isPublicUrl(String requestUri) {
        return PUBLIC_URLS.stream().anyMatch(requestUri::startsWith);
    }
}
