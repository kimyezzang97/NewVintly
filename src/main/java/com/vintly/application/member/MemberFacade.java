package com.vintly.application.member;

import com.vintly.domain.auth.service.AuthService;
import com.vintly.domain.event.MemberEvent;
import com.vintly.domain.event.MemberEventPublisher;
import com.vintly.domain.img.service.ImgService;
import com.vintly.domain.img.service.ImgTransactionHelper;
import com.vintly.domain.member.entity.Member;
import com.vintly.domain.member.service.MemberService;
import com.vintly.interfaces.member.MemberException;
import com.vintly.interfaces.member.MemberRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@Component
@Slf4j
public class MemberFacade {

    private final MemberService memberService;
    private final MemberEventPublisher memberEventPublisher;
    private final AuthService authService;
    private final ImgService imgService;

    @Value("${company.base-url}")
    private String baseUrl;

    public MemberFacade(MemberService memberService, MemberEventPublisher memberEventPublisher,
                        AuthService authService, ImgService imgService) {
        this.memberService = memberService;
        this.memberEventPublisher = memberEventPublisher;
        this.authService = authService;
        this.imgService = imgService;
    }

    // 회원 가입
    @Transactional(rollbackFor = Exception.class)
    public void joinMember(MemberRequest.JoinMember join){
        // member 생성
        String emailCode = memberService.createMember(join);

        // 메일 발송 event 전달
        memberEventPublisher.publish(
                new MemberEvent(join.email(), join.nickname(), "회원가입", "회원가입 메시지", emailCode, baseUrl)
        );
    }

    // 비밀번호 변경 : 비밀번호 갱신 후 기존 세션의 refresh 토큰을 폐기해 재로그인을 유도한다.
    @Transactional(rollbackFor = Exception.class)
    public void changePassword(String email, String currentPassword, String newPassword) {
        memberService.updatePassword(email, currentPassword, newPassword);
        authService.deleteRefreshToken(email);
    }

    // 프로필 사진 변경 : 새 이미지 업로드 후 DB 갱신, 커밋 이후 기존 이미지 파일 삭제 (롤백 시 새 파일 보상 삭제)
    @Transactional(rollbackFor = Exception.class)
    public String updateProfileImage(String email, MultipartFile image) {
        if (image == null || image.isEmpty()) {
            throw new IllegalArgumentException("프로필 사진을 선택해주세요.");
        }

        Member member = memberService.findByEmail(email)
                .orElseThrow(MemberException.MemberNotFoundException::new);

        List<String> uploadedUrls = imgService.uploadImgList(List.of(image), "profile");
        ImgTransactionHelper.deleteOnRollback(imgService, uploadedUrls);

        String newProfileImgPath = uploadedUrls.get(0);
        String oldProfileImgPath = member.getProfileImgPath();
        member.updateProfileImgPath(newProfileImgPath);

        if (oldProfileImgPath != null && !oldProfileImgPath.isBlank()) {
            ImgTransactionHelper.deleteAfterCommit(imgService, List.of(oldProfileImgPath));
        }

        return newProfileImgPath;
    }

    // 프로필 사진 삭제 (기본 아바타로 복귀)
    @Transactional(rollbackFor = Exception.class)
    public void deleteProfileImage(String email) {
        Member member = memberService.findByEmail(email)
                .orElseThrow(MemberException.MemberNotFoundException::new);

        String oldProfileImgPath = member.getProfileImgPath();
        member.clearProfileImgPath();

        if (oldProfileImgPath != null && !oldProfileImgPath.isBlank()) {
            ImgTransactionHelper.deleteAfterCommit(imgService, List.of(oldProfileImgPath));
        }
    }

    // 회원 탈퇴 : member 행 삭제 후 남아있는 refresh 토큰과 프로필 이미지 파일까지 정리
    @Transactional(rollbackFor = Exception.class)
    public void withdrawMember(String email, String password) {
        Member member = memberService.findByEmail(email)
                .orElseThrow(MemberException.MemberNotFoundException::new);

        String oldProfileImgPath = member.getProfileImgPath();
        memberService.withdrawMember(member, password);
        authService.deleteRefreshToken(email);

        if (oldProfileImgPath != null && !oldProfileImgPath.isBlank()) {
            ImgTransactionHelper.deleteAfterCommit(imgService, List.of(oldProfileImgPath));
        }
    }
}
