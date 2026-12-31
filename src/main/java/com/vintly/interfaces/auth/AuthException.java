package com.vintly.interfaces.auth;

import lombok.Getter;

public class AuthException {

    // access 토큰 만료
    public static class AccessExpiredException extends RuntimeException {
        public AccessExpiredException() {
            super("access 토큰이 만료되었습니다.");
        }
    }

    // 카카오 OAuth 로그인 실패 / 설정 미비 / 계정 제한
    @Getter
    public static class KakaoOAuthException extends RuntimeException {
        private final int statusCode;

        public KakaoOAuthException(int statusCode, String message) {
            super(message);
            this.statusCode = statusCode;
        }
    }
}
