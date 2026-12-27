package com.vintly.infra.util;

import com.vintly.domain.member.Use;
import com.vintly.domain.member.entity.Member;
import com.vintly.domain.member.service.CustomUserDetails;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SecurityUtilTest {

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("익명 인증(anonymousUser 문자열 principal)일 때 ClassCastException 대신 IllegalStateException을 던진다.")
    void anonymousAuthenticationThrowsIllegalStateException() {
        // Arrange
        AnonymousAuthenticationToken anon = new AnonymousAuthenticationToken(
                "key", "anonymousUser", List.of(new SimpleGrantedAuthority("ROLE_ANONYMOUS")));
        SecurityContextHolder.getContext().setAuthentication(anon);

        // Act & Assert
        assertThatThrownBy(SecurityUtil::getCurrentEmail)
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(SecurityUtil::getCurrentMemberId)
                .isInstanceOf(IllegalStateException.class);
        assertThat(SecurityUtil.findCurrentEmail()).isEmpty();
        assertThat(SecurityUtil.findCurrentMemberId()).isEmpty();
        assertThat(SecurityUtil.isAdmin()).isFalse();
    }

    @Test
    @DisplayName("isAdmin은 ROLE_ADMIN일 때만 true를 반환한다.")
    void isAdminChecksRoleAdmin() {
        // Arrange — ADMIN
        Member admin = new Member(1L, "admin@test.com", "pw", "admin", null, "ROLE_ADMIN", Use.Y, null, null);
        CustomUserDetails adminDetails = new CustomUserDetails(admin);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(adminDetails, null, adminDetails.getAuthorities()));

        assertThat(SecurityUtil.isAdmin()).isTrue();

        // Arrange — USER
        Member user = new Member(2L, "user@test.com", "pw", "user", null, "ROLE_USER", Use.Y, null, null);
        CustomUserDetails userDetails = new CustomUserDetails(user);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(userDetails, null, userDetails.getAuthorities()));

        assertThat(SecurityUtil.isAdmin()).isFalse();
    }
}
