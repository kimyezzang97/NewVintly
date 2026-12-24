package com.vintly.interfaces.filter.jwt;

import com.vintly.infra.config.jwt.JWTUtil;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class CustomLogoutFilterTest {

    private static final String SECRET = "test-secret-key-for-logout-filter-unit-tests-must-be-32-bytes";

    @Mock private StringRedisTemplate redisTemplate;
    @Mock private FilterChain filterChain;

    private JWTUtil jwtUtil;
    private CustomLogoutFilter filter;

    @BeforeEach
    void setUp() {
        jwtUtil = new JWTUtil(SECRET);
        filter = new CustomLogoutFilter(jwtUtil, redisTemplate);
    }

    @Test
    @DisplayName("변조되거나 깨진 refresh 토큰으로 로그아웃 시 500 대신 400을 반환하고 쿠키를 만료한다.")
    void logoutWithMalformedTokenReturns400AndExpiresCookie() throws Exception {
        // Arrange
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/logout");
        request.setCookies(new Cookie("refresh", "not-a-jwt"));
        MockHttpServletResponse response = new MockHttpServletResponse();

        // Act
        filter.doFilter(request, response, filterChain);

        // Assert
        assertThat(response.getStatus()).isEqualTo(400);
        assertThat(response.getHeader(HttpHeaders.SET_COOKIE)).contains("Max-Age=0");
        verifyNoInteractions(redisTemplate);
    }

    @Test
    @DisplayName("만료된 refresh 토큰으로 로그아웃 시 400을 반환하고 브라우저 잔여 쿠키를 만료한다.")
    void logoutWithExpiredTokenReturns400AndExpiresCookie() throws Exception {
        // Arrange
        String expired = jwtUtil.createJwt("refresh", "user@test.com", "ROLE_USER", 1L, -1_000L);
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/logout");
        request.setCookies(new Cookie("refresh", expired));
        MockHttpServletResponse response = new MockHttpServletResponse();

        // Act
        filter.doFilter(request, response, filterChain);

        // Assert
        assertThat(response.getStatus()).isEqualTo(400);
        assertThat(response.getHeader(HttpHeaders.SET_COOKIE)).contains("Max-Age=0");
        verifyNoInteractions(redisTemplate);
    }

    @Test
    @DisplayName("유효한 refresh 토큰 로그아웃 시 Redis 저장값과 일치할 때만 Lua 스크립트로 삭제하고 쿠키를 만료한다.")
    @SuppressWarnings("unchecked")
    void logoutWithValidTokenExecutesConditionalDeleteAndExpiresCookie() throws Exception {
        // Arrange
        String refresh = jwtUtil.createJwt("refresh", "user@test.com", "ROLE_USER", 1L, 60_000L);
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/logout");
        request.setCookies(new Cookie("refresh", refresh));
        MockHttpServletResponse response = new MockHttpServletResponse();

        // Act
        filter.doFilter(request, response, filterChain);

        // Assert
        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getHeader(HttpHeaders.SET_COOKIE)).contains("Max-Age=0");
        verify(redisTemplate).execute(any(RedisScript.class), eq(List.of("refresh:user@test.com")), eq(refresh));
    }
}
