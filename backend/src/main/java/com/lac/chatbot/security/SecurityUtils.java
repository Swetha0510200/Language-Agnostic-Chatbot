package com.lac.chatbot.security;

import com.lac.chatbot.exception.ForbiddenException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

public final class SecurityUtils {

    private SecurityUtils() {}

    public static UserPrincipal requireCurrentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof UserPrincipal principal)) {
            throw new ForbiddenException("Authenticated user context is required.");
        }
        return principal;
    }

    public static boolean isCurrentUserAdmin() {
        UserPrincipal principal = requireCurrentUser();
        return principal.getRoleNames().contains("ROLE_ADMIN");
    }
}
