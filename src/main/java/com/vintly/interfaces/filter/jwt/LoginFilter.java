package com.vintly.interfaces.filter.jwt;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.vintly.domain.member.repo.MemberRepository;
import com.vintly.domain.member.service.CustomUserDetails;
import com.vintly.infra.config.jwt.JWTUtil;
import com.vintly.infra.util.RefreshCookieUtil;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.util.StreamUtils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.TimeUnit;

// Login 클래스
@Slf4j
public class LoginFilter extends UsernamePasswordAuthenticationFilter {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private final AuthenticationManager authenticationManager;
    private final JWTUtil jwtUtil;
    private final MemberRepository memberRepository;
    private final StringRedisTemplate redisTemplate;

    public LoginFilter(AuthenticationManager authenticationManager, JWTUtil jwtUtil,
                       MemberRepository memberRepository, StringRedisTemplate redisTemplate) {
        this.authenticationManager = authenticationManager;
        this.jwtUtil = jwtUtil;
        this.memberRepository = memberRepository;
        this.redisTemplate = redisTemplate;
    }

    // 로그인 정보를 Authentication Manager 에게 넘긴다. 이후 login 성공, 실패 판단
    @Override
    public Authentication attemptAuthentication(HttpServletRequest request, HttpServletResponse response) throws AuthenticationException {
        String username = "";
        String password = "";
        try {
            ServletInputStream inputStream = request.getInputStream();
            String messageBody = StreamUtils.copyToString(inputStream, StandardCharsets.UTF_8);

            if (messageBody != null && !messageBody.isBlank()) {
                @SuppressWarnings("unchecked")
                Map<String, Object> map = OBJECT_MAPPER.readValue(messageBody, Map.class);
                if (map != null) {
                    Object rawUsername = map.get("username");
                    Object rawPassword = map.get("password");
                    username = rawUsername != null ? String.valueOf(rawUsername) : "";
                    password = rawPassword != null ? String.valueOf(rawPassword) : "";
                }
            }
        } catch (Exception e) {
            log.warn("로그인 요청 파싱 실패 - IP: {}, message: {}", request.getRemoteAddr(), e.getMessage());
        }

        UsernamePasswordAuthenticationToken authToken = new UsernamePasswordAuthenticationToken(username, password, null);

        return authenticationManager.authenticate(authToken);
    }

    // login 성공시
    @Override
    protected void successfulAuthentication(HttpServletRequest request, HttpServletResponse response, FilterChain chain, Authentication authentication) throws IOException {
        String username = authentication.getName();

        CustomUserDetails principal = (CustomUserDetails) authentication.getPrincipal();
        Long memberId = principal.getMemberId();
        String nickname = principal.getNickname();

        Collection<? extends GrantedAuthority> authorities = authentication.getAuthorities();
        Iterator<? extends GrantedAuthority> iterator = authorities.iterator();
        GrantedAuthority auth = iterator.next();
        String role = auth.getAuthority();

        // 토큰 생성
        String access = jwtUtil.createJwt("access", username, role, memberId, 1_800_000L);    // 30분
        String refresh = jwtUtil.createJwt("refresh", username, role, memberId, 259_200_000L); // 3일

        // Refresh 토큰 저장 (이미 인증된 principal의 이메일 사용 — 불필요한 중복 DB 조회 제거)
        addRefreshEntity(username, refresh, 259_200_000L);

        // 응답 설정
        response.setHeader("access", access);
        response.addHeader(HttpHeaders.SET_COOKIE, RefreshCookieUtil.create(refresh).toString());
        response.setStatus(HttpStatus.OK.value());

        // body에 회원 정보 내려주기
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        Map<String, Object> body = Map.of(
                "memberId", memberId,
                "nickname", nickname != null ? nickname : "",
                "role", role
        );
        OBJECT_MAPPER.writeValue(response.getWriter(), body);
    }

    private void addRefreshEntity(String username, String refresh, long expiredMs) {
        String key = "refresh:" + username;
        redisTemplate.opsForValue().set(key, refresh, expiredMs, TimeUnit.MILLISECONDS);
    }

    // login 실패시
    @Override
    protected void unsuccessfulAuthentication(HttpServletRequest request, HttpServletResponse response, AuthenticationException failed) {
        response.setStatus(401);

        // 로그인 실패 시 refresh 쿠키 삭제
        response.addHeader(HttpHeaders.SET_COOKIE, RefreshCookieUtil.expire().toString());
    }
}
