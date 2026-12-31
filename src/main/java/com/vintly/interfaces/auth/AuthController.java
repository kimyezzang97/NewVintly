package com.vintly.interfaces.auth;

import com.vintly.domain.auth.service.AuthService;
import com.vintly.domain.auth.service.KakaoAuthService;
import com.vintly.infra.config.swagger.api.SwaggerAuthApi;
import com.vintly.interfaces.presentation.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;

@RestController
@RequestMapping("/api/v1/auth")
@Validated
@Slf4j
public class AuthController implements SwaggerAuthApi {

    private final AuthService authService;
    private final KakaoAuthService kakaoAuthService;

    public AuthController(AuthService authService, KakaoAuthService kakaoAuthService) {
        this.authService = authService;
        this.kakaoAuthService = kakaoAuthService;
    }

    @Value("${company.base-url}")
    private String companyBaseUrl;

    // 이메일 인증
    @GetMapping("/verify")
    public void verifyMember(@RequestParam String code, @RequestParam String email, HttpServletResponse res){
        Boolean isVerified = authService.verifyEmail(code, email);
        try {
            if (isVerified){
                res.sendRedirect(companyBaseUrl+"/members/verify/join/success");
            } else {
                res.sendRedirect(companyBaseUrl+"/members/verify/join/fail");
            }
        } catch (IOException e){
            log.warn("verifyMember {}", "\uD83D\uDD34 리다이렉트 중 오류 발생");
            log.warn("verifyMember e: {}", e.getMessage());
        }
    }

    // 토큰 재발급
    @PostMapping("/reissue")
    public ResponseEntity<?> reissue(HttpServletRequest request, HttpServletResponse response){
        return authService.reissue(request, response);
    }

    // 카카오 로그인 설정 조회
    @GetMapping("/kakao/config")
    public ApiResponse<AuthResponse.KakaoConfig> getKakaoConfig() {
        return new ApiResponse<>(true, 200, "", kakaoAuthService.getConfig());
    }

    // 카카오 OAuth 로그인
    @PostMapping("/kakao/login")
    public ApiResponse<AuthResponse.KakaoLoginResult> loginWithKakao(
            @Valid @RequestBody AuthRequest.KakaoLogin request,
            HttpServletResponse response
    ) {
        return new ApiResponse<>(
                true,
                200,
                "",
                kakaoAuthService.loginWithKakao(request.code(), request.redirectUri(), response)
        );
    }

}
