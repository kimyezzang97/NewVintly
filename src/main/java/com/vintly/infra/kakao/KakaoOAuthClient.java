package com.vintly.infra.kakao;

import com.fasterxml.jackson.databind.JsonNode;
import com.vintly.interfaces.auth.AuthException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Duration;

@Slf4j
@Component
public class KakaoOAuthClient {

    public record KakaoUserProfile(
            String kakaoId,
            String nickname,
            String email,
            boolean emailValid,
            boolean emailVerified
    ) {
        public boolean hasVerifiedEmail() {
            return email != null && !email.isBlank() && emailValid && emailVerified;
        }
    }

    private final RestClient restClient;
    private final String restApiKey;
    private final String clientSecret;
    private final String tokenUri;
    private final String userInfoUri;

    public KakaoOAuthClient(
            @Value("${kakao.oauth.rest-api-key:}") String restApiKey,
            @Value("${kakao.oauth.client-secret:}") String clientSecret,
            @Value("${kakao.oauth.token-uri:https://kauth.kakao.com/oauth/token}") String tokenUri,
            @Value("${kakao.oauth.user-info-uri:https://kapi.kakao.com/v2/user/me}") String userInfoUri
    ) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(5));
        factory.setReadTimeout(Duration.ofSeconds(10));
        this.restClient = RestClient.builder().requestFactory(factory).build();
        this.restApiKey = restApiKey != null ? restApiKey.trim() : "";
        this.clientSecret = clientSecret != null ? clientSecret.trim() : "";
        this.tokenUri = tokenUri;
        this.userInfoUri = userInfoUri;
    }

    public String exchangeAuthorizationCode(String code, String redirectUri) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "authorization_code");
        form.add("client_id", restApiKey);
        form.add("redirect_uri", redirectUri);
        form.add("code", code);
        if (!clientSecret.isBlank()) {
            form.add("client_secret", clientSecret);
        }

        try {
            JsonNode body = restClient.post()
                    .uri(tokenUri)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .body(JsonNode.class);

            String accessToken = body != null ? body.path("access_token").asText("") : "";
            if (accessToken.isBlank()) {
                log.warn("카카오 토큰 응답에 access_token이 없습니다.");
                throw new AuthException.KakaoOAuthException(502, "카카오 인증 토큰을 받지 못했습니다. 다시 시도해 주세요.");
            }
            return accessToken;
        } catch (AuthException.KakaoOAuthException e) {
            throw e;
        } catch (RestClientException e) {
            log.warn("카카오 인가 코드 교환 실패: {}", e.getMessage());
            throw new AuthException.KakaoOAuthException(400, "카카오 인증이 만료되었거나 유효하지 않습니다. 다시 로그인해 주세요.");
        }
    }

    public KakaoUserProfile fetchUserProfile(String kakaoAccessToken) {
        try {
            JsonNode body = restClient.get()
                    .uri(userInfoUri)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + kakaoAccessToken)
                    .retrieve()
                    .body(JsonNode.class);

            if (body == null || !body.hasNonNull("id")) {
                log.warn("카카오 사용자 정보 응답에 id가 없습니다.");
                throw new AuthException.KakaoOAuthException(502, "카카오 사용자 정보를 불러오지 못했습니다.");
            }

            String kakaoId = body.path("id").asText("").trim();
            if (kakaoId.isBlank()) {
                throw new AuthException.KakaoOAuthException(502, "카카오 사용자 식별자를 확인하지 못했습니다.");
            }

            JsonNode account = body.path("kakao_account");
            JsonNode profile = account.path("profile");
            String nickname = profile.path("nickname").asText("").trim();
            if (nickname.isBlank()) {
                nickname = body.path("properties").path("nickname").asText("").trim();
            }

            String email = account.path("email").asText("").trim();
            boolean emailValid = account.path("is_email_valid").asBoolean(false);
            boolean emailVerified = account.path("is_email_verified").asBoolean(false);

            return new KakaoUserProfile(
                    kakaoId,
                    nickname,
                    email.isBlank() ? null : email,
                    emailValid,
                    emailVerified
            );
        } catch (AuthException.KakaoOAuthException e) {
            throw e;
        } catch (RestClientException e) {
            log.warn("카카오 사용자 정보 조회 실패: {}", e.getMessage());
            throw new AuthException.KakaoOAuthException(502, "카카오 사용자 정보를 불러오지 못했습니다. 잠시 후 다시 시도해 주세요.");
        }
    }
}
