package com.vintly.domain.member.entity;

import com.vintly.domain.BaseEntity;
import com.vintly.domain.member.AuthProvider;
import com.vintly.domain.member.Use;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Comment;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;


@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@EntityListeners(AuditingEntityListener.class) // JPA 생성 시간 자동 적용
@Entity(name = "member")
@Table(name = "member", uniqueConstraints = {
        @UniqueConstraint(name = "uk_member_email", columnNames = {"email"}),
        @UniqueConstraint(name = "uk_member_nickname", columnNames = {"nickname"}),
        @UniqueConstraint(name = "uk_member_kakao_id", columnNames = {"kakao_id"})
})
public class Member extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "member_id")
    private Long memberId;

    @Comment("이메일")
    @Column(nullable = false, length = 64)
    private String email;

    @Comment("비밀번호")
    @Column(nullable = false)
    private String password;

    @Comment("닉네임")
    @Column(nullable = false, length = 30)
    private String nickname;

    @Comment("인증번호")
    @Column(name = "email_code", length = 20)
    private String emailCode;

    @Comment("계정 레벨")
    @Column(name = "role")
    private String role;

    @Comment("[계정 이용 상태] 사용: Y, 추방: X, 대기: K")
    @Enumerated(value = EnumType.STRING)
    @Column(name = "use_status")
    private Use useStatus;

    @Comment("추방 일시 (추방 시에만 기록, 탈퇴는 행을 삭제하므로 남지 않는다)")
    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    @Comment("닉네임 최종 변경 일시")
    @Column(name = "nickname_updated_at")
    private LocalDateTime nicknameUpdatedAt;

    @Comment("가입 경로 (LOCAL, KAKAO)")
    @Enumerated(EnumType.STRING)
    @Column(name = "auth_provider", nullable = false, length = 20, columnDefinition = "varchar(20) default 'LOCAL'")
    private AuthProvider authProvider = AuthProvider.LOCAL;

    @Comment("카카오 회원 고유 ID")
    @Column(name = "kakao_id", length = 64)
    private String kakaoId;

    @Comment("프로필 이미지 URL (선택)")
    @Column(name = "profile_img_path", length = 500)
    private String profileImgPath;

    @Comment("회원 한 줄 소개 (선택)")
    @Column(name = "bio", length = 150)
    private String bio;

    // 기존 일반 회원 생성자 (기존 호출부 및 테스트 호환 유지)
    public Member(Long memberId, String email, String password, String nickname,
                  String emailCode, String role, Use useStatus,
                  LocalDateTime deletedAt, LocalDateTime nicknameUpdatedAt) {
        this(memberId, email, password, nickname, emailCode, role, useStatus,
                deletedAt, nicknameUpdatedAt, AuthProvider.LOCAL, null);
    }

    public Member(Long memberId, String email, String password, String nickname,
                  String emailCode, String role, Use useStatus,
                  LocalDateTime deletedAt, LocalDateTime nicknameUpdatedAt,
                  AuthProvider authProvider, String kakaoId) {
        this.memberId = memberId;
        this.email = email;
        this.password = password;
        this.nickname = nickname;
        this.emailCode = emailCode;
        this.role = role;
        this.useStatus = useStatus;
        this.deletedAt = deletedAt;
        this.nicknameUpdatedAt = nicknameUpdatedAt;
        this.authProvider = authProvider != null ? authProvider : AuthProvider.LOCAL;
        this.kakaoId = kakaoId;
    }

    public static Member createKakaoMember(String email, String encodedRandomPassword, String nickname, String kakaoId) {
        return new Member(
                null,
                email,
                encodedRandomPassword,
                nickname,
                null,
                "ROLE_USER",
                Use.Y,
                null,
                null,
                AuthProvider.KAKAO,
                kakaoId
        );
    }

    public AuthProvider getAuthProvider() {
        return authProvider != null ? authProvider : AuthProvider.LOCAL;
    }

    public boolean isSocialOnly() {
        return getAuthProvider() != AuthProvider.LOCAL;
    }

    public void linkKakao(String kakaoId) {
        this.kakaoId = kakaoId;
    }

    public void enableMember(){
        this.useStatus = Use.Y;
        this.emailCode = null;
    }

    public void changeNickname(String nickname) {
        this.nickname = nickname;
        this.nicknameUpdatedAt = LocalDateTime.now();
    }

    public void changePassword(String encodedPassword) {
        this.password = encodedPassword;
    }

    public void updateProfileImgPath(String profileImgPath) {
        if (profileImgPath == null || profileImgPath.trim().isEmpty()) {
            this.profileImgPath = null;
            return;
        }
        this.profileImgPath = profileImgPath.trim();
    }

    public void clearProfileImgPath() {
        this.profileImgPath = null;
    }

    public void updateBio(String bio) {
        if (bio == null || bio.trim().isEmpty()) {
            this.bio = null;
            return;
        }
        String trimmed = bio.trim();
        if (trimmed.length() > 150) {
            throw new IllegalArgumentException("한 줄 소개는 150자 이하로 입력해주세요.");
        }
        this.bio = trimmed;
    }

    public void vanMember(LocalDateTime deletedAt){
        this.deletedAt = deletedAt;
        this.useStatus = Use.X;
    }

    /**
     * 추방 해제.
     *
     * <p>이메일 인증을 완료하지 않은 계정(emailCode 존재)은 인증대기(K)로 원복해
     * 추방→복구 경로로 이메일 인증을 우회하는 것을 방지하고, 인증 완료 계정은 정상(Y)으로 복구한다.
     */
    public Use unbanMember() {
        if (this.useStatus != Use.X) {
            throw new IllegalStateException("추방(X) 상태인 회원만 추방 해제할 수 있습니다.");
        }
        this.useStatus = (this.emailCode != null && !this.emailCode.isBlank()) ? Use.K : Use.Y;
        this.deletedAt = null;
        return this.useStatus;
    }

    /** 권한 변경 (ROLE_USER ↔ ROLE_ADMIN) */
    public void changeRole(String newRole) {
        if (!"ROLE_USER".equals(newRole) && !"ROLE_ADMIN".equals(newRole)) {
            throw new IllegalArgumentException("지원하지 않는 권한입니다: " + newRole);
        }
        this.role = newRole;
    }
}
