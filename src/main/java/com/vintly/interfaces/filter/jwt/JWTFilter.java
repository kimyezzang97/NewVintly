package com.vintly.interfaces.filter.jwt;

import com.vintly.domain.auth.service.AuthService;
import com.vintly.domain.member.entity.Member;
import com.vintly.domain.member.service.CustomUserDetails;
import com.vintly.infra.config.jwt.JWTUtil;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Set;

@Slf4j
public class JWTFilter extends OncePerRequestFilter {

    private static final Set<String> SKIP_EXACT_PATHS = Set.of(
            "/login",
            "/logout",
            "/api/v1/members/join"
    );

    private final JWTUtil jwtUtil;
    private final StringRedisTemplate redisTemplate;

    public JWTFilter(JWTUtil jwtUtil) {
        this(jwtUtil, null);
    }

    public JWTFilter(JWTUtil jwtUtil, StringRedisTemplate redisTemplate) {
        this.jwtUtil = jwtUtil;
        this.redisTemplate = redisTemplate;
    }

    /**
     * 로그인·로그아웃·재발급·이메일 인증·회원가입 경로는 만료된 access 헤더가 남아 있어도 차단하지 않는다.
     */
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String uri = request.getRequestURI();
        if (uri == null) {
            return false;
        }
        return SKIP_EXACT_PATHS.contains(uri) || uri.startsWith("/api/v1/auth/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain) throws ServletException, IOException {
        String accessToken = request.getHeader("access");

        // 토큰이 없거나 공백뿐이면 다음 필터로 넘김
        if (accessToken == null || accessToken.isBlank()) {
            filterChain.doFilter(request, response);
            return;
        }

        // 1회 파싱으로 서명·만료·클레임을 한 번에 검증
        Claims claims;
        try {
            claims = jwtUtil.parseClaims(accessToken);
        } catch (ExpiredJwtException e) {
            log.warn("access token expired - URI: {}, IP: {}, {}",
                    request.getRequestURI(), request.getRemoteAddr(), describeExpiredToken(e));
            sendUnauthorized(response, "access token expired");
            return;
        } catch (JwtException | IllegalArgumentException e) {
            log.warn("invalid access token - URI: {}, IP: {}, reason: {}", request.getRequestURI(), request.getRemoteAddr(), e.getMessage());
            sendUnauthorized(response, "invalid access token");
            return;
        }

        String category = claims.get("category", String.class);
        if (!"access".equals(category)) {
            log.warn("invalid access token (category: {}) - URI: {}, IP: {}", category, request.getRequestURI(), request.getRemoteAddr());
            sendUnauthorized(response, "invalid access token");
            return;
        }

        String username = claims.get("username", String.class);
        String role = claims.get("role", String.class);
        Long memberId = claims.get("memberId", Long.class);
        if (username == null || role == null || memberId == null) {
            log.warn("invalid access token (missing claims) - URI: {}, IP: {}", request.getRequestURI(), request.getRemoteAddr());
            sendUnauthorized(response, "invalid access token");
            return;
        }

        // 추방·권한 강등 등으로 무효화 시각 이전에 발급된 잔여 access 토큰은 즉시 차단한다.
        if (isTokenRevoked(memberId, claims)) {
            log.warn("revoked access token - memberId: {}, URI: {}, IP: {}", memberId, request.getRequestURI(), request.getRemoteAddr());
            sendUnauthorized(response, "access token revoked");
            return;
        }

        Member member = new Member(memberId, username, null, null,
                null, role, null, null, null);

        CustomUserDetails customUserDetails = new CustomUserDetails(member);

        Authentication authToken = new UsernamePasswordAuthenticationToken(customUserDetails, null, customUserDetails.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(authToken);

        filterChain.doFilter(request, response);
    }

    private String describeExpiredToken(ExpiredJwtException e) {
        Claims claims = e.getClaims();
        if (claims == null) {
            return "email: unknown, exp: unknown";
        }

        String email = claims.get("username", String.class);
        Date expiration = claims.getExpiration();
        if (expiration == null) {
            return String.format("email: %s, exp: unknown", email);
        }

        long minutesAgo = Duration.between(expiration.toInstant(), Instant.now()).toMinutes();
        return String.format("email: %s, exp: %s (%d분 경과)", email, expiration.toInstant(), minutesAgo);
    }

    private boolean isTokenRevoked(Long memberId, Claims claims) {
        if (redisTemplate == null) {
            return false;
        }
        try {
            ValueOperations<String, String> ops = redisTemplate.opsForValue();
            if (ops == null) {
                return false;
            }
            String revokedAtStr = ops.get(AuthService.REVOKED_MEMBER_KEY_PREFIX + memberId);
            if (revokedAtStr == null || revokedAtStr.isBlank()) {
                return false;
            }
            long revokedAtMs = Long.parseLong(revokedAtStr);
            Date issuedAt = claims.getIssuedAt();
            return issuedAt == null || issuedAt.getTime() <= revokedAtMs;
        } catch (Exception e) {
            log.warn("Redis access token revocation check failed - memberId: {}, reason: {}", memberId, e.getMessage());
            return false;
        }
    }

    private void sendUnauthorized(HttpServletResponse response, String message) throws IOException {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write("{\"success\":false,\"code\":401,\"msg\":\"" + message + "\",\"data\":null}");
    }
}
