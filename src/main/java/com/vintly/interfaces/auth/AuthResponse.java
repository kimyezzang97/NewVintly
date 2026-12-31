package com.vintly.interfaces.auth;

import io.swagger.v3.oas.annotations.media.Schema;

public class AuthResponse {

    public record KakaoConfig(
            @Schema(description = "카카오 로그인 활성화 여부")
            boolean enabled,

            @Schema(description = "카카오 REST API 키 (공개 OAuth client_id)")
            String clientId
    ) {}

    public record KakaoLoginResult(
            @Schema(description = "회원 ID")
            Long memberId,

            @Schema(description = "닉네임")
            String nickname,

            @Schema(description = "이메일")
            String email,

            @Schema(description = "권한")
            String role,

            @Schema(description = "가입 경로 (LOCAL, KAKAO)")
            String authProvider,

            @Schema(description = "이번 로그인으로 신규 가입되었는지 여부")
            boolean newMember
    ) {}
}
