package com.vintly.interfaces.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public class AuthRequest {

    public record KakaoLogin(
            @Schema(description = "카카오 인가 코드")
            @NotBlank(message = "카카오 인가 코드가 필요합니다.")
            String code,

            @Schema(description = "카카오 로그인 시 사용한 Redirect URI", example = "https://vintly.co.kr/auth/kakao/callback")
            @NotBlank(message = "Redirect URI가 필요합니다.")
            String redirectUri
    ) {}
}
