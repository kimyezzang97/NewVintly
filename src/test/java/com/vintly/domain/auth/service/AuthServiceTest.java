package com.vintly.domain.auth.service;

import com.vintly.domain.member.Use;
import com.vintly.domain.member.entity.Member;
import com.vintly.domain.member.repo.MemberRepository;
import com.vintly.infra.config.jwt.JWTUtil;
import io.jsonwebtoken.Jwts;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    private static final String SECRET = "test-secret-key-for-jwt-unit-tests-must-be-32-bytes-or-more";
    private static final String EMAIL = "test@example.com";
    private static final String ROLE = "ROLE_USER";
    private static final Long MEMBER_ID = 1L;

    @Mock
    private MemberRepository memberRepository;

    @Mock
    private StringRedisTemplate redisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    private JWTUtil jwtUtil;
    private AuthService authService;
    private SecretKey secretKey;

    @BeforeEach
    void setUp() {
        jwtUtil = new JWTUtil(SECRET);
        authService = new AuthService(jwtUtil, redisTemplate, memberRepository);
        secretKey = new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    @Test
    @DisplayName("대기(K) 상태이고 24시간 이내인 회원은 이메일 인증에 성공하며 인증 코드는 비워진다.")
    void verifyEmailActivatesPendingMemberAndClearsCode() {
        // Arrange
        Member pending = createMember(Use.K, ROLE, "123456", LocalDateTime.now().minusHours(1));
        when(memberRepository.findByEmailCodeAndEmail("123456", EMAIL)).thenReturn(Optional.of(pending));

        // Act
        Boolean verified = authService.verifyEmail("123456", EMAIL);

        // Assert
        assertThat(verified).isTrue();
        assertThat(pending.getUseStatus()).isEqualTo(Use.Y);
        assertThat(pending.getEmailCode()).isNull();
    }

    @Test
    @DisplayName("추방(X) 회원이 예전 인증 링크를 다시 호출해도 스스로 활성화되지 않는다.")
    void verifyEmailRejectsBannedMember() {
        // Arrange
        Member banned = createMember(Use.X, ROLE, "123456", LocalDateTime.now().minusHours(1));
        when(memberRepository.findByEmailCodeAndEmail("123456", EMAIL)).thenReturn(Optional.of(banned));

        // Act
        Boolean verified = authService.verifyEmail("123456", EMAIL);

        // Assert
        assertThat(verified).isFalse();
        assertThat(banned.getUseStatus()).isEqualTo(Use.X);
    }

    @Test
    @DisplayName("가입 후 24시간이 지난 대기(K) 회원의 인증 링크는 만료되어 실패한다.")
    void verifyEmailRejectsExpiredPendingMember() {
        // Arrange
        Member expired = createMember(Use.K, ROLE, "123456", LocalDateTime.now().minusHours(25));
        when(memberRepository.findByEmailCodeAndEmail("123456", EMAIL)).thenReturn(Optional.of(expired));

        // Act
        Boolean verified = authService.verifyEmail("123456", EMAIL);

        // Assert
        assertThat(verified).isFalse();
        assertThat(expired.getUseStatus()).isEqualTo(Use.K);
    }

    @Test
    @DisplayName("재발급 시 로그인과 동일하게 access는 30분, refresh는 3일짜리로 발급되고 Redis CAS로 원자 교체된다.")
    @SuppressWarnings("unchecked")
    void reissueUsesSameTokenLifetimeAsLogin() {
        // Arrange
        String refresh = jwtUtil.createJwt("refresh", EMAIL, ROLE, MEMBER_ID, 259_200_000L);
        String redisKey = "refresh:" + EMAIL;
        Member activeMember = createMember(Use.Y, ROLE, null, LocalDateTime.now().minusDays(1));

        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(redisKey)).thenReturn(refresh);
        when(memberRepository.findByEmail(EMAIL)).thenReturn(Optional.of(activeMember));
        when(redisTemplate.execute(any(RedisScript.class), eq(List.of(redisKey)), eq(refresh), anyString(), eq("259200000")))
                .thenReturn(1L);

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new Cookie("refresh", refresh));
        MockHttpServletResponse response = new MockHttpServletResponse();

        // Act
        authService.reissue(request, response);

        // Assert
        assertThat(response.getStatus()).isEqualTo(200);
        verify(redisTemplate, never()).hasKey(anyString());

        String newAccess = response.getHeader("access");
        assertThat(newAccess).isNotNull();
        assertThat(jwtUtil.getCategory(newAccess)).isEqualTo("access");
        assertThat(lifetime(newAccess)).isEqualTo(1_800_000L);

        Cookie refreshCookie = findCookie(response, "refresh");
        assertThat(refreshCookie).isNotNull();
        String newRefresh = refreshCookie.getValue();
        assertThat(jwtUtil.getCategory(newRefresh)).isEqualTo("refresh");
        assertThat(lifetime(newRefresh)).isEqualTo(259_200_000L);
        assertThat(refreshCookie.getMaxAge()).isEqualTo(3 * 24 * 60 * 60);

        assertThat(response.getHeader(HttpHeaders.SET_COOKIE))
                .contains("SameSite=None")
                .contains("Secure")
                .contains("HttpOnly");

        verify(redisTemplate).execute(any(RedisScript.class), eq(List.of(redisKey)), eq(refresh), eq(newRefresh), eq("259200000"));
    }

    @Test
    @DisplayName("동시 재발급 경합으로 Redis CAS 교체에 실패하면 401을 반환하고 세션을 폐기한다.")
    @SuppressWarnings("unchecked")
    void reissueRejectsWhenAtomicSwapFails() {
        // Arrange
        String refresh = jwtUtil.createJwt("refresh", EMAIL, ROLE, MEMBER_ID, 259_200_000L);
        String redisKey = "refresh:" + EMAIL;
        Member activeMember = createMember(Use.Y, ROLE, null, LocalDateTime.now().minusDays(1));

        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(redisKey)).thenReturn(refresh);
        when(memberRepository.findByEmail(EMAIL)).thenReturn(Optional.of(activeMember));
        when(redisTemplate.execute(any(RedisScript.class), eq(List.of(redisKey)), eq(refresh), anyString(), eq("259200000")))
                .thenReturn(0L);

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new Cookie("refresh", refresh));
        MockHttpServletResponse response = new MockHttpServletResponse();

        // Act
        var result = authService.reissue(request, response);

        // Assert
        assertThat(result.getStatusCode().value()).isEqualTo(401);
        verify(redisTemplate).delete(redisKey);
        assertThat(response.getHeader(HttpHeaders.SET_COOKIE)).contains("Max-Age=0");
    }

    @Test
    @DisplayName("추방(X) 회원이 재발급을 시도하면 401을 반환하고 Redis 키와 쿠키를 즉시 폐기한다.")
    void reissueRejectsBannedMemberAndRevokesSession() {
        // Arrange
        String refresh = jwtUtil.createJwt("refresh", EMAIL, ROLE, MEMBER_ID, 259_200_000L);
        String redisKey = "refresh:" + EMAIL;
        Member bannedMember = createMember(Use.X, ROLE, null, LocalDateTime.now().minusDays(2));

        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(redisKey)).thenReturn(refresh);
        when(memberRepository.findByEmail(EMAIL)).thenReturn(Optional.of(bannedMember));

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new Cookie("refresh", refresh));
        MockHttpServletResponse response = new MockHttpServletResponse();

        // Act
        var result = authService.reissue(request, response);

        // Assert
        assertThat(result.getStatusCode().value()).isEqualTo(401);
        verify(redisTemplate).delete(redisKey);
        assertThat(response.getHeader(HttpHeaders.SET_COOKIE)).contains("Max-Age=0");
    }

    @Test
    @DisplayName("DB에 존재하지 않는(탈퇴한) 회원이 재발급을 시도하면 401을 반환하고 세션을 폐기한다.")
    void reissueRejectsMissingMemberAndRevokesSession() {
        // Arrange
        String refresh = jwtUtil.createJwt("refresh", EMAIL, ROLE, MEMBER_ID, 259_200_000L);
        String redisKey = "refresh:" + EMAIL;

        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(redisKey)).thenReturn(refresh);
        when(memberRepository.findByEmail(EMAIL)).thenReturn(Optional.empty());

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new Cookie("refresh", refresh));
        MockHttpServletResponse response = new MockHttpServletResponse();

        // Act
        var result = authService.reissue(request, response);

        // Assert
        assertThat(result.getStatusCode().value()).isEqualTo(401);
        verify(redisTemplate).delete(redisKey);
        assertThat(response.getHeader(HttpHeaders.SET_COOKIE)).contains("Max-Age=0");
    }

    @Test
    @DisplayName("권한이 강등된 회원이 기존 ADMIN refresh 토큰으로 재발급하면 DB의 최신 권한(ROLE_USER)으로 발급된다.")
    @SuppressWarnings("unchecked")
    void reissueUsesLatestRoleFromDatabase() {
        // Arrange
        String oldAdminRefresh = jwtUtil.createJwt("refresh", EMAIL, "ROLE_ADMIN", MEMBER_ID, 259_200_000L);
        String redisKey = "refresh:" + EMAIL;
        Member demotedMember = createMember(Use.Y, "ROLE_USER", null, LocalDateTime.now().minusDays(2));

        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(redisKey)).thenReturn(oldAdminRefresh);
        when(memberRepository.findByEmail(EMAIL)).thenReturn(Optional.of(demotedMember));
        when(redisTemplate.execute(any(RedisScript.class), eq(List.of(redisKey)), eq(oldAdminRefresh), anyString(), eq("259200000")))
                .thenReturn(1L);

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new Cookie("refresh", oldAdminRefresh));
        MockHttpServletResponse response = new MockHttpServletResponse();

        // Act
        var result = authService.reissue(request, response);

        // Assert
        assertThat(result.getStatusCode().value()).isEqualTo(200);
        String newAccess = response.getHeader("access");
        assertThat(jwtUtil.getRole(newAccess)).isEqualTo("ROLE_USER");
        Cookie refreshCookie = findCookie(response, "refresh");
        assertThat(refreshCookie).isNotNull();
        assertThat(jwtUtil.getRole(refreshCookie.getValue())).isEqualTo("ROLE_USER");
    }

    @Test
    @DisplayName("refresh 쿠키가 없으면 401을 반환한다.")
    void reissueFailsWhenNoRefreshCookie() {
        // Arrange
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        // Act
        var result = authService.reissue(request, response);

        // Assert
        assertThat(result.getStatusCode().value()).isEqualTo(401);
    }

    @Test
    @DisplayName("만료된 refresh 토큰이면 401을 반환하고 쿠키를 만료한다.")
    void reissueFailsWhenRefreshTokenExpired() {
        // Arrange
        String expiredRefresh = jwtUtil.createJwt("refresh", EMAIL, ROLE, MEMBER_ID, -1_000L);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new Cookie("refresh", expiredRefresh));
        MockHttpServletResponse response = new MockHttpServletResponse();

        // Act
        var result = authService.reissue(request, response);

        // Assert
        assertThat(result.getStatusCode().value()).isEqualTo(401);
        assertThat(response.getHeader(HttpHeaders.SET_COOKIE)).contains("Max-Age=0");
    }

    @Test
    @DisplayName("access 토큰이 refresh 쿠키에 담겨오면(category 불일치) 401을 반환한다.")
    void reissueFailsWhenCategoryIsNotRefresh() {
        // Arrange
        String accessAsRefresh = jwtUtil.createJwt("access", EMAIL, ROLE, MEMBER_ID, 259_200_000L);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new Cookie("refresh", accessAsRefresh));
        MockHttpServletResponse response = new MockHttpServletResponse();

        // Act
        var result = authService.reissue(request, response);

        // Assert
        assertThat(result.getStatusCode().value()).isEqualTo(401);
    }

    @Test
    @DisplayName("Redis에 저장된 refresh 토큰과 값이 다르면 401을 반환하고 Redis 키를 삭제한다.")
    void reissueFailsAndDeletesKeyWhenStoredTokenMismatches() {
        // Arrange
        String refresh = jwtUtil.createJwt("refresh", EMAIL, ROLE, MEMBER_ID, 259_200_000L);
        String redisKey = "refresh:" + EMAIL;

        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(redisKey)).thenReturn("different-token");

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new Cookie("refresh", refresh));
        MockHttpServletResponse response = new MockHttpServletResponse();

        // Act
        var result = authService.reissue(request, response);

        // Assert
        assertThat(result.getStatusCode().value()).isEqualTo(401);
        verify(redisTemplate).delete(redisKey);
    }

    @Test
    @DisplayName("refresh 토큰을 삭제하면 해당 이메일의 Redis 키가 제거된다.")
    void deleteRefreshTokenRemovesRedisKey() {
        // Arrange
        String redisKey = "refresh:" + EMAIL;

        // Act
        authService.deleteRefreshToken(EMAIL);

        // Assert
        verify(redisTemplate).delete(redisKey);
    }

    private Member createMember(Use useStatus, String role, String emailCode, LocalDateTime createdAt) {
        Member member = new Member(MEMBER_ID, EMAIL, "encoded-pw", "nick", emailCode, role, useStatus, null, null);
        ReflectionTestUtils.setField(member, "createdAt", createdAt);
        return member;
    }

    private long lifetime(String token) {
        var claims = Jwts.parser().verifyWith(secretKey).build()
                .parseSignedClaims(token)
                .getPayload();
        return claims.getExpiration().getTime() - claims.getIssuedAt().getTime();
    }

    private Cookie findCookie(MockHttpServletResponse response, String name) {
        for (Cookie cookie : response.getCookies()) {
            if (cookie.getName().equals(name)) {
                return cookie;
            }
        }
        return null;
    }
}
