package com.vintly.infra.util;

import com.vintly.domain.member.service.CustomUserDetails;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

public class SecurityUtil {

    public static String getCurrentEmail() {
        return getCurrentUserDetails().getUsername();
    }

    public static Long getCurrentMemberId() {
        return getCurrentUserDetails().getMemberId();
    }

    public static Optional<String> findCurrentEmail() {
        return findCurrentUserDetails().map(CustomUserDetails::getUsername);
    }

    public static Optional<Long> findCurrentMemberId() {
        return findCurrentUserDetails().map(CustomUserDetails::getMemberId);
    }

    public static boolean isAdmin() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            return false;
        }
        return authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority()));
    }

    private static Optional<CustomUserDetails> findCurrentUserDetails() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof CustomUserDetails principal)) {
            return Optional.empty();
        }
        return Optional.of(principal);
    }

    private static CustomUserDetails getCurrentUserDetails() {
        return findCurrentUserDetails()
                .orElseThrow(() -> new IllegalStateException("인증 정보가 존재하지 않습니다."));
    }
}
