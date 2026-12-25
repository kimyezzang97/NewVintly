package com.vintly.interfaces.filter.jwt;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.vintly.infra.config.jwt.JWTUtil;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.MalformedJwtException;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.LoggerFactory;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.Duration;
import java.time.Instant;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class JWTFilterTest {

    @Mock
    private JWTUtil jwtUtil;

    @Mock
    private FilterChain filterChain;

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("access 헤더가 없거나 공백이면 인증 없이 다음 필터로 넘어간다.")
    void shouldPassThroughWhenNoOrBlankAccessHeader() throws Exception {
        // Arrange
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/boards");
        request.addHeader("access", "   ");
        MockHttpServletResponse response = new MockHttpServletResponse();
        JWTFilter jwtFilter = new JWTFilter(jwtUtil);

        // Act
        jwtFilter.doFilter(request, response, filterChain);

        // Assert
        verify(filterChain).doFilter(request, response);
        verifyNoInteractions(jwtUtil);
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    @DisplayName("로그인·재발급·로그아웃·회원가입 경로는 만료된 access 헤더가 있어도 JWTFilter를 건너뛴다.")
    void shouldSkipFilterOnAuthLifecyclePaths() throws Exception {
        JWTFilter jwtFilter = new JWTFilter(jwtUtil);
        for (String uri : new String[]{"/login", "/logout", "/api/v1/auth/reissue", "/api/v1/auth/verify", "/api/v1/members/join"}) {
            MockHttpServletRequest request = new MockHttpServletRequest("POST", uri);
            request.addHeader("access", "expired-token");
            MockHttpServletResponse response = new MockHttpServletResponse();

            jwtFilter.doFilter(request, response, filterChain);
        }

        verify(filterChain, times(5)).doFilter(any(), any());
        verifyNoInteractions(jwtUtil);
    }

    @Test
    @DisplayName("만료된 access 토큰이면 401과 만료 메시지를 반환하고 필터체인을 진행하지 않는다.")
    void shouldReturn401WhenAccessTokenExpired() throws Exception {
        // Arrange
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/boards");
        request.addHeader("access", "expired-token");
        MockHttpServletResponse response = new MockHttpServletResponse();
        JWTFilter jwtFilter = new JWTFilter(jwtUtil);

        when(jwtUtil.parseClaims("expired-token"))
                .thenThrow(new ExpiredJwtException(null, null, "token expired"));

        // Act
        jwtFilter.doFilter(request, response, filterChain);

        // Assert
        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getContentAsString()).contains("access token expired");
        verify(filterChain, never()).doFilter(any(), any());
    }

    @Test
    @DisplayName("만료 로그에 토큰 주인의 이메일과 만료 시각, 경과 시간이 함께 남는다.")
    void shouldLogOwnerAndElapsedTimeWhenAccessTokenExpired() throws Exception {
        // Arrange
        Instant expiredAt = Instant.now().minus(Duration.ofMinutes(10));
        Claims claims = Jwts.claims()
                .add("username", "test@example.com")
                .expiration(Date.from(expiredAt))
                .build();

        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/boards");
        request.addHeader("access", "expired-token");
        MockHttpServletResponse response = new MockHttpServletResponse();
        JWTFilter jwtFilter = new JWTFilter(jwtUtil);

        when(jwtUtil.parseClaims("expired-token"))
                .thenThrow(new ExpiredJwtException(null, claims, "token expired"));

        Logger filterLogger = (Logger) LoggerFactory.getLogger(JWTFilter.class);
        ListAppender<ILoggingEvent> logs = new ListAppender<>();
        logs.start();
        filterLogger.addAppender(logs);

        try {
            // Act
            jwtFilter.doFilter(request, response, filterChain);

            // Assert
            assertThat(logs.list).hasSize(1);
            assertThat(logs.list.get(0).getFormattedMessage())
                    .contains("email: test@example.com")
                    .contains("10분 경과");
        } finally {
            filterLogger.detachAppender(logs);
        }
    }

    @Test
    @DisplayName("변조되거나 형식이 깨진 access 토큰이면 500이 아니라 401을 반환한다.")
    void shouldReturn401InsteadOf500WhenAccessTokenIsMalformed() throws Exception {
        // Arrange
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/boards");
        request.addHeader("access", "malformed-token");
        MockHttpServletResponse response = new MockHttpServletResponse();
        JWTFilter jwtFilter = new JWTFilter(jwtUtil);

        when(jwtUtil.parseClaims("malformed-token")).thenThrow(new MalformedJwtException("broken token"));

        // Act
        jwtFilter.doFilter(request, response, filterChain);

        // Assert
        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getContentAsString()).contains("invalid access token");
        verify(filterChain, never()).doFilter(any(), any());
    }

    @Test
    @DisplayName("category가 access가 아니면 401을 반환한다.")
    void shouldReturn401WhenCategoryIsNotAccess() throws Exception {
        // Arrange
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/boards");
        request.addHeader("access", "refresh-token-in-access-header");
        MockHttpServletResponse response = new MockHttpServletResponse();
        JWTFilter jwtFilter = new JWTFilter(jwtUtil);

        Claims claims = Jwts.claims()
                .add("category", "refresh")
                .add("username", "test@example.com")
                .add("role", "ROLE_USER")
                .add("memberId", 1L)
                .build();
        when(jwtUtil.parseClaims("refresh-token-in-access-header")).thenReturn(claims);

        // Act
        jwtFilter.doFilter(request, response, filterChain);

        // Assert
        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getContentAsString()).contains("invalid access token");
        verify(filterChain, never()).doFilter(any(), any());
    }

    @Test
    @DisplayName("유효한 access 토큰이면 1회 파싱으로 SecurityContext에 인증 정보를 설정하고 다음 필터로 진행한다.")
    void shouldAuthenticateWhenAccessTokenValid() throws Exception {
        // Arrange
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/boards");
        request.addHeader("access", "valid-token");
        MockHttpServletResponse response = new MockHttpServletResponse();
        JWTFilter jwtFilter = new JWTFilter(jwtUtil);

        Claims claims = Jwts.claims()
                .add("category", "access")
                .add("username", "test@example.com")
                .add("role", "ROLE_USER")
                .add("memberId", 1L)
                .build();
        when(jwtUtil.parseClaims("valid-token")).thenReturn(claims);

        // Act
        jwtFilter.doFilter(request, response, filterChain);

        // Assert
        verify(jwtUtil, times(1)).parseClaims("valid-token");
        verify(filterChain).doFilter(request, response);
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNotNull();
        assertThat(SecurityContextHolder.getContext().getAuthentication().getName()).isEqualTo("test@example.com");
    }

    @Test
    @DisplayName("Redis에 기록된 무효화 시각 이전에 발급된 access 토큰은 즉시 401로 차단된다.")
    void shouldRejectRevokedAccessTokenIssuedBeforeRevocation() throws Exception {
        // Arrange
        org.springframework.data.redis.core.StringRedisTemplate redisTemplate =
                mock(org.springframework.data.redis.core.StringRedisTemplate.class);
        @SuppressWarnings("unchecked")
        org.springframework.data.redis.core.ValueOperations<String, String> valueOps =
                mock(org.springframework.data.redis.core.ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOps);

        long now = System.currentTimeMillis();
        when(valueOps.get("revoked:member:5")).thenReturn(String.valueOf(now));

        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/members/me");
        request.addHeader("access", "old-banned-token");
        MockHttpServletResponse response = new MockHttpServletResponse();
        JWTFilter jwtFilter = new JWTFilter(jwtUtil, redisTemplate);

        Claims claims = Jwts.claims()
                .issuedAt(new Date(now - 10_000L))
                .add("category", "access")
                .add("username", "banned@example.com")
                .add("role", "ROLE_USER")
                .add("memberId", 5L)
                .build();
        when(jwtUtil.parseClaims("old-banned-token")).thenReturn(claims);

        // Act
        jwtFilter.doFilter(request, response, filterChain);

        // Assert
        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getContentAsString()).contains("access token revoked");
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        verify(filterChain, never()).doFilter(any(), any());
    }

    @Test
    @DisplayName("무효화 시각 이후에 새로 발급된 access 토큰은 정상 통과한다.")
    void shouldAllowAccessTokenIssuedAfterRevocation() throws Exception {
        // Arrange
        org.springframework.data.redis.core.StringRedisTemplate redisTemplate =
                mock(org.springframework.data.redis.core.StringRedisTemplate.class);
        @SuppressWarnings("unchecked")
        org.springframework.data.redis.core.ValueOperations<String, String> valueOps =
                mock(org.springframework.data.redis.core.ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOps);

        long revokedAt = System.currentTimeMillis() - 60_000L;
        when(valueOps.get("revoked:member:5")).thenReturn(String.valueOf(revokedAt));

        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/members/me");
        request.addHeader("access", "fresh-token");
        MockHttpServletResponse response = new MockHttpServletResponse();
        JWTFilter jwtFilter = new JWTFilter(jwtUtil, redisTemplate);

        Claims claims = Jwts.claims()
                .issuedAt(new Date(revokedAt + 10_000L))
                .add("category", "access")
                .add("username", "restored@example.com")
                .add("role", "ROLE_USER")
                .add("memberId", 5L)
                .build();
        when(jwtUtil.parseClaims("fresh-token")).thenReturn(claims);

        // Act
        jwtFilter.doFilter(request, response, filterChain);

        // Assert
        verify(filterChain).doFilter(request, response);
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNotNull();
    }
}
