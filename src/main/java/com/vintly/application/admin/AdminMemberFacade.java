package com.vintly.application.admin;

import com.vintly.domain.auth.service.AuthService;
import com.vintly.domain.member.Use;
import com.vintly.domain.member.entity.Member;
import com.vintly.domain.member.repo.MemberRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Component
@RequiredArgsConstructor
public class AdminMemberFacade {

    private final MemberRepository memberRepository;
    private final AuthService authService;

    @Transactional(readOnly = true)
    public Page<Member> getMemberPage(String keyword, Use status, Pageable pageable) {
        return memberRepository.findAdminMembers(keyword, status, pageable);
    }

    @Transactional(readOnly = true)
    public MemberStatusCounts getStatusCounts() {
        return new MemberStatusCounts(
                memberRepository.countAll(),
                memberRepository.countByUseStatus(Use.Y),
                memberRepository.countByUseStatus(Use.K),
                memberRepository.countByUseStatus(Use.X)
        );
    }

    /**
     * 회원 추방 (Use.X + deletedAt 기록 + Redis Refresh 토큰 즉시 폐기).
     *
     * <p>자기 자신은 추방할 수 없다.
     */
    @Transactional(rollbackFor = Exception.class)
    public void banMember(Long targetMemberId, String currentAdminEmail) {
        Member target = memberRepository.findById(targetMemberId)
                .orElseThrow(() -> new EntityNotFoundException("해당 회원을 찾을 수 없습니다."));

        if (currentAdminEmail != null && target.getEmail().equalsIgnoreCase(currentAdminEmail)) {
            throw new IllegalStateException("자기 자신은 추방할 수 없습니다.");
        }
        if (target.getUseStatus() == Use.X) {
            throw new IllegalStateException("이미 추방된 회원입니다.");
        }

        target.vanMember(LocalDateTime.now());
        authService.deleteRefreshToken(target.getEmail());
        authService.revokeAccessToken(target.getMemberId());
    }

    /**
     * 회원 추방 해제 (인증 완료 계정은 Use.Y, 미인증 계정은 Use.K로 원복 + 무효화 키 제거).
     */
    @Transactional(rollbackFor = Exception.class)
    public Use unbanMember(Long targetMemberId) {
        Member target = memberRepository.findById(targetMemberId)
                .orElseThrow(() -> new EntityNotFoundException("해당 회원을 찾을 수 없습니다."));

        Use restoredStatus = target.unbanMember();
        authService.clearAccessTokenRevocation(target.getMemberId());
        return restoredStatus;
    }

    /**
     * 회원 권한 변경 (ROLE_USER ↔ ROLE_ADMIN).
     *
     * <p>자기 자신의 ROLE_ADMIN 권한은 박탈할 수 없으며, 관리자 권한 해제 시 잔여 Refresh 토큰을 폐기한다.
     */
    @Transactional(rollbackFor = Exception.class)
    public void changeRole(Long targetMemberId, String newRole, String currentAdminEmail) {
        Member target = memberRepository.findById(targetMemberId)
                .orElseThrow(() -> new EntityNotFoundException("해당 회원을 찾을 수 없습니다."));

        if (currentAdminEmail != null
                && target.getEmail().equalsIgnoreCase(currentAdminEmail)
                && !"ROLE_ADMIN".equals(newRole)) {
            throw new IllegalStateException("자기 자신의 관리자 권한은 해제할 수 없습니다.");
        }

        boolean demoted = "ROLE_ADMIN".equals(target.getRole()) && !"ROLE_ADMIN".equals(newRole);
        target.changeRole(newRole);
        if (demoted) {
            authService.deleteRefreshToken(target.getEmail());
            authService.revokeAccessToken(target.getMemberId());
        }
    }

    public record MemberStatusCounts(long total, long active, long pending, long banned) {}
}
