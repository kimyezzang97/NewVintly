package com.vintly.domain.auth.service;

import com.vintly.domain.member.Use;
import com.vintly.domain.member.entity.Member;
import com.vintly.domain.member.repo.MemberRepository;
import com.vintly.infra.config.jwt.JWTUtil;
import com.vintly.infra.util.RefreshCookieUtil;
import com.vintly.interfaces.presentation.ApiResponse;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
@Slf4j
public class AuthService {

    public static final String REVOKED_MEMBER_KEY_PREFIX = "revoked:member:";

    private static final long ACCESS_TTL_MS = 1_800_000L;    // 30분
    private static final long REFRESH_TTL_MS = 259_200_000L; // 3일
    private static final Duration ACCESS_REVOCATION_TTL = Duration.ofMinutes(35); // Access TTL(30분) + 여유 5분

    // 동시 reissue 요청 시 기존 토큰과 정확히 일치하는 단 1건만 새 토큰으로 원자 교체한다 (CAS).
    private static final DefaultRedisScript<Long> ROTATE_REFRESH_SCRIPT = new DefaultRedisScript<>(
            "if redis.call('get', KEYS[1]) == ARGV[1] then "
                    + "redis.call('psetex', KEYS[1], tonumber(ARGV[3]), ARGV[2]); "
                    + "return 1 "
                    + "else return 0 end",
            Long.class
    );

    private final JWTUtil jwtUtil;
    private final StringRedisTemplate redisTemplate;
    private final MemberRepository memberRepository;

    public AuthService(JWTUtil jwtUtil, StringRedisTemplate redisTemplate, MemberRepository memberRepository) {
        this.jwtUtil = jwtUtil;
        this.redisTemplate = redisTemplate;
        this.memberRepository = memberRepository;
    }

    // 계정 인증
    @Transactional(rollbackFor = Exception.class)
    public Boolean verifyEmail(String code, String email) {
        Optional<Member> optionalMember = memberRepository.findByEmailCodeAndEmail(code, email);

        if (optionalMember.isEmpty()) {
            log.info("이메일 인증 실패 {}", email);
            return false;
        }

        Member member = optionalMember.get();
        if (member.getUseStatus() != Use.K) {
            log.warn("이메일 인증 거부 - 대기(K) 상태가 아닌 계정: {}, status: {}", email, member.getUseStatus());
            return false;
        }
        if (member.getCreatedAt() == null || member.getCreatedAt().isBefore(LocalDateTime.now().minusDays(1))) {
            log.info("이메일 인증 실패 - 만료된 인증 링크: {}", email);
            return false;
        }

        member.enableMember();
        return true;
    }

    // refresh 토큰으로 재발급
    public ResponseEntity<?> reissue(HttpServletRequest request, HttpServletResponse response) {
        String refresh = null;
        Cookie[] cookies = request.getCookies();
        if (cookies != null) {
            for (Cookie cookie : cookies) {
                if ("refresh".equals(cookie.getName())) {
                    refresh = cookie.getValue();
                    break;
                }
            }
        }

        if (refresh == null || refresh.isBlank()) {
            log.warn("reissue 실패 - refresh token 없음, URI: {}, IP: {}", request.getRequestURI(), request.getRemoteAddr());
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(new ApiResponse<>(false, 401, "refresh token null", null));
        }

        // 1회 파싱으로 서명·만료·클레임 검증
        Claims claims;
        try {
            claims = jwtUtil.parseClaims(refresh);
        } catch (ExpiredJwtException e) {
            String expiredEmail = e.getClaims() != null ? e.getClaims().get("username", String.class) : "unknown";
            log.info("refresh 토큰 만료 email : {}", expiredEmail);
            response.addHeader(HttpHeaders.SET_COOKIE, RefreshCookieUtil.expire().toString());
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(new ApiResponse<>(false, 401, "refresh token expired", null));
        } catch (JwtException | IllegalArgumentException e) {
            log.warn("reissue 실패 - 유효하지 않은 refresh token, IP: {}, reason: {}", request.getRemoteAddr(), e.getMessage());
            response.addHeader(HttpHeaders.SET_COOKIE, RefreshCookieUtil.expire().toString());
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(new ApiResponse<>(false, 401, "invalid refresh token", null));
        }

        String category = claims.get("category", String.class);
        String username = claims.get("username", String.class);
        if (!"refresh".equals(category) || username == null || username.isBlank()) {
            log.warn("reissue 실패 - 유효하지 않은 토큰 category: {}, IP: {}", category, request.getRemoteAddr());
            response.addHeader(HttpHeaders.SET_COOKIE, RefreshCookieUtil.expire().toString());
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(new ApiResponse<>(false, 401, "invalid refresh token", null));
        }

        // 불필요한 hasKey 없이 단일 GET으로 조회
        String redisKey = "refresh:" + username;
        String storedRefreshToken = redisTemplate.opsForValue().get(redisKey);
        if (storedRefreshToken == null) {
            log.warn("reissue 실패 - Redis에 refresh token 없음, email: {}, IP: {}", username, request.getRemoteAddr());
            response.addHeader(HttpHeaders.SET_COOKIE, RefreshCookieUtil.expire().toString());
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(new ApiResponse<>(false, 401, "invalid refresh token", null));
        }
        if (!storedRefreshToken.equals(refresh)) {
            redisTemplate.delete(redisKey);
            response.addHeader(HttpHeaders.SET_COOKIE, RefreshCookieUtil.expire().toString());
            log.info("refreshToken not equal {}", username);
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(new ApiResponse<>(false, 401, "invalid refresh token", null));
        }

        // DB에서 최신 회원 상태·권한을 검증한다 (추방·탈퇴·권한 강등 회원의 무한 재발급 차단)
        Optional<Member> optionalMember = memberRepository.findByEmail(username);
        if (optionalMember.isEmpty() || optionalMember.get().getUseStatus() != Use.Y) {
            redisTemplate.delete(redisKey);
            response.addHeader(HttpHeaders.SET_COOKIE, RefreshCookieUtil.expire().toString());
            log.warn("reissue 거부 - 비활성/미존재 회원: {}, IP: {}", username, request.getRemoteAddr());
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(new ApiResponse<>(false, 401, "invalid refresh token", null));
        }

        Member member = optionalMember.get();
        String role = member.getRole();
        Long memberId = member.getMemberId();
        String newAccess = jwtUtil.createJwt("access", username, role, memberId, ACCESS_TTL_MS);
        String newRefresh = jwtUtil.createJwt("refresh", username, role, memberId, REFRESH_TTL_MS);

        // Redis Lua CAS로 동시 재발급 경합 차단
        Long rotated = redisTemplate.execute(
                ROTATE_REFRESH_SCRIPT,
                List.of(redisKey),
                refresh,
                newRefresh,
                String.valueOf(REFRESH_TTL_MS)
        );
        if (rotated == null || rotated != 1L) {
            redisTemplate.delete(redisKey);
            response.addHeader(HttpHeaders.SET_COOKIE, RefreshCookieUtil.expire().toString());
            log.warn("reissue 경합/재사용 감지 - email: {}, IP: {}", username, request.getRemoteAddr());
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(new ApiResponse<>(false, 401, "invalid refresh token", null));
        }

        log.info("reissue 성공 - email: {}, IP: {}", username, request.getRemoteAddr());
        response.setHeader("access", newAccess);
        response.addHeader(HttpHeaders.SET_COOKIE, RefreshCookieUtil.create(newRefresh).toString());

        return new ResponseEntity<>(HttpStatus.OK);
    }

    // refresh 토큰 폐기 (탈퇴·비밀번호 변경·추방 시 잔여 토큰으로 재발급되는 것을 막음)
    public void deleteRefreshToken(String email) {
        redisTemplate.delete("refresh:" + email);
    }

    // access 토큰 즉시 무효화 기준 시각 기록 (추방·권한 강등 시 만료 전 잔여 access 토큰 차단)
    public void revokeAccessToken(Long memberId) {
        if (memberId == null) return;
        redisTemplate.opsForValue().set(
                REVOKED_MEMBER_KEY_PREFIX + memberId,
                String.valueOf(System.currentTimeMillis()),
                ACCESS_REVOCATION_TTL
        );
    }

    // 추방 해제 시 무효화 키 제거
    public void clearAccessTokenRevocation(Long memberId) {
        if (memberId == null) return;
        redisTemplate.delete(REVOKED_MEMBER_KEY_PREFIX + memberId);
    }
}
