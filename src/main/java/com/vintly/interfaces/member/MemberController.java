package com.vintly.interfaces.member;

import com.vintly.application.member.MemberFacade;
import com.vintly.domain.member.entity.Member;
import com.vintly.domain.member.service.MemberService;
import com.vintly.infra.config.swagger.api.SwaggerMemberApi;
import com.vintly.infra.util.RefreshCookieUtil;
import com.vintly.infra.util.SecurityUtil;
import com.vintly.interfaces.presentation.ApiResponse;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/members")
@Validated
public class MemberController implements SwaggerMemberApi {

    private final MemberService memberService;
    private final MemberFacade memberFacade;

    @Autowired
    public MemberController(MemberService memberService, MemberFacade memberFacade) {
        this.memberService = memberService;
        this.memberFacade = memberFacade;
    }

    // 내 정보 조회
    @GetMapping("/me")
    public ApiResponse<MemberResponse.Me> getMe() {
        String email = SecurityUtil.getCurrentEmail();
        Member member = memberService.findByEmail(email)
                .orElseThrow(MemberException.MemberNotFoundException::new);
        return new ApiResponse<>(true, 200, "", MemberResponse.Me.from(member));
    }

     // nickname 중복 체크
    @GetMapping("/nickname/{nickname}")
    public ApiResponse<?> getChkNickname(@PathVariable("nickname") @NotBlank String nickname){
        if (!nickname.matches("^(?!del_)[가-힣A-Za-z0-9_-]{2,10}$")) throw new MemberException.NicknameValidException();
        if (memberService.getChkNickname(nickname)) return new ApiResponse<>(false, 409, "이미 사용중인 닉네임입니다.", null);

        return new ApiResponse<>(true, 200, "사용 가능한 닉네임입니다.", null);
    }

    // email 중복 체크
    @GetMapping("/email/{email}")
    public ApiResponse<?> getChkEmail(@PathVariable("email") @NotBlank @Email @Size(max = 64) String email){
        if (memberService.getChkEmail(email)) return new ApiResponse<>(false, 409, "이미 사용중인 이메일입니다.", null);

        return new ApiResponse<>(true, 200, "사용 가능한 이메일입니다.", null);
    }

     // 회원가입
    @PostMapping("/join")
    public ApiResponse<?> createMember(@Valid @RequestBody MemberRequest.JoinMember join){
        memberFacade.joinMember(join);
        return new ApiResponse<>(true, 200, "회원가입에 성공하였습니다. 이메일 인증을 완료 해주세요.", null);
    }

    // 닉네임 변경
    @PatchMapping("/me/nickname")
    public ApiResponse<?> updateNickname(@Valid @RequestBody MemberRequest.ChangeNickname request) {
        memberService.updateNickname(SecurityUtil.getCurrentEmail(), request.nickname());
        return new ApiResponse<>(true, 200, "닉네임이 변경되었습니다.", null);
    }

    // 비밀번호 변경 (기존 refresh 토큰 폐기 + 쿠키 만료)
    @PatchMapping("/me/password")
    public ApiResponse<?> updatePassword(@Valid @RequestBody MemberRequest.ChangePassword request, HttpServletResponse response) {
        memberFacade.changePassword(SecurityUtil.getCurrentEmail(), request.currentPassword(), request.newPassword());
        response.addHeader(HttpHeaders.SET_COOKIE, RefreshCookieUtil.expire().toString());
        return new ApiResponse<>(true, 200, "비밀번호가 변경되었습니다.", null);
    }

    // 프로필 사진 변경
    @PatchMapping(value = "/me/profile-image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<MemberResponse.ProfileImage> updateProfileImage(@RequestPart("image") MultipartFile image) {
        String profileImgPath = memberFacade.updateProfileImage(SecurityUtil.getCurrentEmail(), image);
        return new ApiResponse<>(true, 200, "프로필 사진이 변경되었습니다.", new MemberResponse.ProfileImage(profileImgPath));
    }

    // 프로필 사진 삭제
    @DeleteMapping("/me/profile-image")
    public ApiResponse<MemberResponse.ProfileImage> deleteProfileImage() {
        memberFacade.deleteProfileImage(SecurityUtil.getCurrentEmail());
        return new ApiResponse<>(true, 200, "프로필 사진이 삭제되었습니다.", new MemberResponse.ProfileImage(null));
    }

    // 한 줄 소개 변경
    @PatchMapping("/me/bio")
    public ApiResponse<MemberResponse.Bio> updateBio(@Valid @RequestBody MemberRequest.ChangeBio request) {
        String updated = memberService.updateBio(SecurityUtil.getCurrentEmail(), request.bio());
        return new ApiResponse<>(true, 200, "한 줄 소개가 저장되었습니다.", new MemberResponse.Bio(updated));
    }

    // 회원 탈퇴 (refresh 쿠키 만료 헤더 포함; 소셜 전용 계정은 password 생략 가능)
    @DeleteMapping("/me")
    public ApiResponse<?> withdrawMember(@RequestBody(required = false) MemberRequest.WithdrawMember request, HttpServletResponse response) {
        String password = request != null ? request.password() : null;
        memberFacade.withdrawMember(SecurityUtil.getCurrentEmail(), password);
        response.addHeader(HttpHeaders.SET_COOKIE, RefreshCookieUtil.expire().toString());
        return new ApiResponse<>(true, 200, "회원 탈퇴가 완료되었습니다.", null);
    }
}
