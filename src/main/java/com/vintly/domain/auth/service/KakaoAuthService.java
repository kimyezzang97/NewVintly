package com.vintly.domain.auth.service;

import com.vintly.domain.member.entity.Member;
import com.vintly.domain.member.service.MemberService;
import com.vintly.infra.config.jwt.JWTUtil;
import com.vintly.infra.kakao.KakaoOAuthClient;
import com.vintly.infra.util.RefreshCookieUtil;
import com.vintly.interfaces.auth.AuthException;
import com.vintly.interfaces.auth.AuthResponse;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
public class KakaoAuthService {

    private static final long ACCESS_TTL_MS = 1_800_000L;    // 30분
    private static final long REFRESH_TTL_MS = 259_200_000L; // 3일
    private static final String DEFAULT_CALLBACK_PATH = "/auth/kakao/callback";

    private final KakaoOAuthClient kakaoOAuthClient;
    private final MemberService memberService;
    private final JWTUtil jwtUtil;
    private final StringRedisTemplate redisTemplate;
    private final String restApiKey;
    private final Set<String> allowedRedirectUris;

    public KakaoAuthService(
            KakaoOAuthClient kakaoOAuthClient,
            MemberService memberService,
            JWTUtil jwtUtil,
            StringRedisTemplate redisTemplate,
            @Value("${kakao.oauth.rest-api-key:}") String restApiKey,
            @Value("${kakao.oauth.allowed-redirect-uris:}") String allowedRedirectUrisRaw,
            @Value("${cors.allowed-origins:}") String corsAllowedOriginsRaw
    ) {
        this.kakaoOAuthClient = kakaoOAuthClient;
        this.memberService = memberService;
        this.jwtUtil = jwtUtil;
        this.redisTemplate = redisTemplate;
        this.restApiKey = restApiKey != null ? restApiKey.trim() : "";
        this.allowedRedirectUris = buildAllowedRedirectUris(allowedRedirectUrisRaw, corsAllowedOriginsRaw);
    }

    public AuthResponse.KakaoConfig getConfig() {
        boolean enabled = !restApiKey.isBlank();
        return new AuthResponse.KakaoConfig(enabled, enabled ? restApiKey : "");
    }

    public AuthResponse.KakaoLoginResult loginWithKakao(
            String code,
            String redirectUri,
            HttpServletResponse response
    ) {
        if (restApiKey.isBlank()) {
            throw new AuthException.KakaoOAuthException(503, "카카오 로그인이 아직 설정되지 않았습니다.");
        }

        String normalizedRedirectUri = redirectUri != null ? redirectUri.trim() : "";
        if (!allowedRedirectUris.contains(normalizedRedirectUri)) {
            log.warn("허용되지 않은 카카오 Redirect URI 요청 차단: {}", normalizedRedirectUri);
            throw new AuthException.KakaoOAuthException(400, "허용되지 않은 Redirect URI입니다.");
        }

        // 외부 HTTP 호출은 DB 트랜잭션 바깥에서 수행해 커넥션 점유를 최소화한다
        String kakaoAccessToken = kakaoOAuthClient.exchangeAuthorizationCode(code.trim(), normalizedRedirectUri);
        KakaoOAuthClient.KakaoUserProfile profile = kakaoOAuthClient.fetchUserProfile(kakaoAccessToken);

        MemberService.KakaoMemberResult result = memberService.findOrRegisterKakaoMember(profile);
        Member member = result.member();

        String username = member.getEmail();
        String role = member.getRole();
        Long memberId = member.getMemberId();

        String access = jwtUtil.createJwt("access", username, role, memberId, ACCESS_TTL_MS);
        String refresh = jwtUtil.createJwt("refresh", username, role, memberId, REFRESH_TTL_MS);

        redisTemplate.opsForValue().set("refresh:" + username, refresh, REFRESH_TTL_MS, TimeUnit.MILLISECONDS);

        response.setHeader("access", access);
        response.addHeader(HttpHeaders.SET_COOKIE, RefreshCookieUtil.create(refresh).toString());

        log.info("카카오 로그인 성공 - memberId: {}, newMember: {}", memberId, result.newMember());

        return new AuthResponse.KakaoLoginResult(
                memberId,
                member.getNickname(),
                member.getEmail(),
                role,
                member.getAuthProvider().name(),
                result.newMember()
        );
    }

    private static Set<String> buildAllowedRedirectUris(String explicitRaw, String corsOriginsRaw) {
        Set<String> uris = new LinkedHashSet<>();

        if (explicitRaw != null && !explicitRaw.isBlank()) {
            Arrays.stream(explicitRaw.split(","))
                    .map(String::trim)
                    .filter(s -> !s.isBlank())
                    .forEach(uris::add);
            return uris;
        }

        if (corsOriginsRaw != null && !corsOriginsRaw.isBlank()) {
            Arrays.stream(corsOriginsRaw.split(","))
                    .map(String::trim)
                    .filter(s -> !s.isBlank())
                    .map(origin -> origin.endsWith("/") ? origin.substring(0, origin.length() - 1) : origin)
                    .forEach(origin -> uris.add(origin + DEFAULT_CALLBACK_PATH));
        }

        return uris;
    }
}
