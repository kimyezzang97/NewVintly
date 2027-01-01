package com.vintly.interfaces.member;

import com.vintly.domain.member.entity.Member;
import io.swagger.v3.oas.annotations.media.Schema;

public class MemberResponse {

    public record Me(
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

            @Schema(description = "프로필 이미지 URL (미등록 시 null)")
            String profileImgPath
    ) {
        public static Me from(Member member) {
            return new Me(
                    member.getMemberId(),
                    member.getNickname(),
                    member.getEmail(),
                    member.getRole(),
                    member.getAuthProvider().name(),
                    member.getProfileImgPath()
            );
        }
    }

    public record ProfileImage(
            @Schema(description = "변경된 프로필 이미지 URL (삭제 시 null)")
            String profileImgPath
    ) {}
}
