package com.vintly.interfaces.filter.jwt;

import com.vintly.infra.config.jwt.JWTUtil;
import com.vintly.infra.util.RefreshCookieUtil;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.http.HttpHeaders;
import org.springframework.web.filter.GenericFilterBean;

import java.io.IOException;
import java.util.List;

public class CustomLogoutFilter extends GenericFilterBean {

    // 현재 Redis에 저장된 refresh 토큰과 요청 토큰이 일치할 때만 삭제해 구토큰의 타 세션 로그아웃 악용을 막는다.
    private static final DefaultRedisScript<Long> DELETE_IF_MATCH_SCRIPT = new DefaultRedisScript<>(
            "if redis.call('get', KEYS[1]) == ARGV[1] then return redis.call('del', KEYS[1]) else return 0 end",
            Long.class
    );

    private final JWTUtil jwtUtil;
    private final StringRedisTemplate redisTemplate;

    public CustomLogoutFilter(JWTUtil jwtUtil, StringRedisTemplate redisTemplate) {
        this.jwtUtil = jwtUtil;
        this.redisTemplate = redisTemplate;
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain) throws IOException, ServletException {
        doFilter((HttpServletRequest) request, (HttpServletResponse) response, chain);
    }

    private void doFilter(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain) throws IOException, ServletException {
        if (!"/logout".equals(request.getRequestURI()) || !"POST".equalsIgnoreCase(request.getMethod())) {
            filterChain.doFilter(request, response);
            return;
        }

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
            response.addHeader(HttpHeaders.SET_COOKIE, RefreshCookieUtil.expire().toString());
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }

        Claims claims;
        try {
            claims = jwtUtil.parseClaims(refresh);
        } catch (JwtException | IllegalArgumentException e) {
            // 만료·변조 토큰이어도 브라우저의 잔여 refresh 쿠키는 반드시 정리한다.
            response.addHeader(HttpHeaders.SET_COOKIE, RefreshCookieUtil.expire().toString());
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }

        String category = claims.get("category", String.class);
        String username = claims.get("username", String.class);
        if (!"refresh".equals(category) || username == null || username.isBlank()) {
            response.addHeader(HttpHeaders.SET_COOKIE, RefreshCookieUtil.expire().toString());
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }

        String redisKey = "refresh:" + username;
        redisTemplate.execute(DELETE_IF_MATCH_SCRIPT, List.of(redisKey), refresh);

        response.addHeader(HttpHeaders.SET_COOKIE, RefreshCookieUtil.expire().toString());
        response.setStatus(HttpServletResponse.SC_OK);
    }
}
