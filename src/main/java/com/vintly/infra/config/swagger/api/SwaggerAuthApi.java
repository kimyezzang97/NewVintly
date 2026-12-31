package com.vintly.infra.config.swagger.api;

import com.vintly.interfaces.auth.AuthRequest;
import com.vintly.interfaces.auth.AuthResponse;
import com.vintly.interfaces.presentation.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

@Tag(name = "Auth", description = "인증 관련 API")
public interface SwaggerAuthApi {

    @Operation(summary = "이메일 인증", description = "회원가입 후 이메일로 발송된 코드로 이메일 인증을 완료합니다.")
    void verifyMember(
            @Parameter(description = "인증 코드", example = "123456") @RequestParam String code,
            @Parameter(description = "인증할 이메일", example = "user@example.com") @RequestParam String email,
            HttpServletResponse res
    );

    @Operation(summary = "토큰 재발급", description = "Refresh 토큰으로 Access 토큰을 재발급합니다.")
    ResponseEntity<?> reissue(HttpServletRequest request, HttpServletResponse response);

    @Operation(summary = "카카오 로그인 설정 조회", description = "카카오 로그인 활성화 여부와 공개 OAuth clientId를 반환합니다.")
    ApiResponse<AuthResponse.KakaoConfig> getKakaoConfig();

    @Operation(summary = "카카오 OAuth 로그인", description = "카카오 인가 코드로 로그인(미가입 시 자동 가입)하고 JWT Access/Refresh 토큰을 발급합니다.")
    ApiResponse<AuthResponse.KakaoLoginResult> loginWithKakao(
            @Valid @RequestBody AuthRequest.KakaoLogin request,
            HttpServletResponse response
    );
}
