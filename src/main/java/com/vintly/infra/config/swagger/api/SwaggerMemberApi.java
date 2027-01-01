package com.vintly.infra.config.swagger.api;

import com.vintly.interfaces.member.MemberRequest;
import com.vintly.interfaces.member.MemberResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.multipart.MultipartFile;

@Tag(name = "Member", description = "회원 관련 API")
public interface SwaggerMemberApi {

    @Operation(summary = "내 정보 조회", description = "현재 로그인한 회원의 정보를 조회합니다.", security = @SecurityRequirement(name = "access"))
    com.vintly.interfaces.presentation.ApiResponse<MemberResponse.Me> getMe();

    @Operation(summary = "닉네임 중복 체크", description = "해당 닉네임의 중복을 체크합니다.")
    com.vintly.interfaces.presentation.ApiResponse<?> getChkNickname(@PathVariable("nickname") @NotBlank String nickname);

    @Operation(summary = "이메일 중복 체크", description = "해당 이메일의 중복을 체크합니다.")
    @ApiResponses(value = {
            @ApiResponse(
                    responseCode = "200",
                    description = "이메일 사용 가능 응답",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    name = "사용 가능 이메일",
                                    summary = "사용 가능 이메일 응답",
                                    value = """
                        {
                          "success": true,
                          "code": 200,
                          "message": "사용 가능한 이메일입니다.",
                          "data": null
                        }
                        """
                            )
                    )
            ),
            @ApiResponse(
                    responseCode = "409",
                    description = "이미 사용중인 이메일",
                    content = @Content(
                            mediaType = "application/json",
                            examples = @ExampleObject(
                                    name = "사용 중",
                                    summary = "이미 사용 중인 이메일",
                                    value = """
                        {
                          "success": false,
                          "code": 409,
                          "message": "이미 사용중인 이메일입니다.",
                          "data": null
                        }
                        """
                            )
                    )
            )
    })
    com.vintly.interfaces.presentation.ApiResponse<?> getChkEmail(@Parameter(description = "중복 체크할 이메일", example = "vintage@example.com") @PathVariable("email") @NotBlank @Email @Size(max = 64) String email);

    @Operation(summary = "회원가입", description = "해당 정보로 회원가입합니다.")
    com.vintly.interfaces.presentation.ApiResponse<?> createMember(@Valid @RequestBody MemberRequest.JoinMember join);

    @Operation(summary = "닉네임 변경", description = "현재 로그인한 회원의 닉네임을 변경합니다.", security = @SecurityRequirement(name = "access"))
    com.vintly.interfaces.presentation.ApiResponse<?> updateNickname(@Valid @RequestBody MemberRequest.ChangeNickname request);

    @Operation(summary = "비밀번호 변경", description = "현재 로그인한 회원의 비밀번호를 변경합니다.", security = @SecurityRequirement(name = "access"))
    com.vintly.interfaces.presentation.ApiResponse<?> updatePassword(@Valid @RequestBody MemberRequest.ChangePassword request, HttpServletResponse response);

    @Operation(summary = "프로필 사진 변경", description = "현재 로그인한 회원의 프로필 사진을 업로드/변경합니다.", security = @SecurityRequirement(name = "access"))
    com.vintly.interfaces.presentation.ApiResponse<MemberResponse.ProfileImage> updateProfileImage(@RequestPart("image") MultipartFile image);

    @Operation(summary = "프로필 사진 삭제", description = "현재 로그인한 회원의 프로필 사진을 삭제하고 기본 아바타로 초기화합니다.", security = @SecurityRequirement(name = "access"))
    com.vintly.interfaces.presentation.ApiResponse<MemberResponse.ProfileImage> deleteProfileImage();

    @Operation(summary = "한 줄 소개 변경", description = "현재 로그인한 회원의 프로필 한 줄 소개를 수정하거나 초기화합니다.", security = @SecurityRequirement(name = "access"))
    com.vintly.interfaces.presentation.ApiResponse<MemberResponse.Bio> updateBio(@Valid @RequestBody MemberRequest.ChangeBio request);

    @Operation(summary = "회원 탈퇴", description = "현재 로그인한 회원 정보를 삭제합니다. 작성한 게시글/댓글은 작성자명이 del_{memberId}로 익명화된 채 남고, 좋아요는 함께 삭제됩니다. 복구는 불가합니다.", security = @SecurityRequirement(name = "access"))
    com.vintly.interfaces.presentation.ApiResponse<?> withdrawMember(@RequestBody(required = false) MemberRequest.WithdrawMember request, HttpServletResponse response);
}
