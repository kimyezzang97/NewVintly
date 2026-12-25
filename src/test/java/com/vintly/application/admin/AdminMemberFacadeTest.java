package com.vintly.application.admin;

import com.vintly.domain.auth.service.AuthService;
import com.vintly.domain.member.Use;
import com.vintly.domain.member.entity.Member;
import com.vintly.domain.member.repo.MemberRepository;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class AdminMemberFacadeTest {

    @Mock private MemberRepository memberRepository;
    @Mock private AuthService authService;

    @InjectMocks
    private AdminMemberFacade adminMemberFacade;

    private Member member(Long id, String email, String role, Use status) {
        return new Member(id, email, "pw", "nick" + id, null, role, status,
                status == Use.X ? LocalDateTime.now().minusDays(1) : null, null);
    }

    @Test
    @DisplayName("다른 회원을 추방하면 Use.X + deletedAt이 설정되고 Redis Refresh 토큰이 폐기된다.")
    void banMember_setsBannedAndDeletesRefreshToken() {
        Member target = member(2L, "user@test.com", "ROLE_USER", Use.Y);
        given(memberRepository.findById(2L)).willReturn(Optional.of(target));

        adminMemberFacade.banMember(2L, "admin@test.com");

        assertThat(target.getUseStatus()).isEqualTo(Use.X);
        assertThat(target.getDeletedAt()).isNotNull();
        verify(authService).deleteRefreshToken("user@test.com");
    }

    @Test
    @DisplayName("자기 자신을 추방하려 하면 IllegalStateException이 발생하고 상태가 변경되지 않는다.")
    void banMember_self_throwsIllegalState() {
        Member self = member(1L, "admin@test.com", "ROLE_ADMIN", Use.Y);
        given(memberRepository.findById(1L)).willReturn(Optional.of(self));

        assertThatThrownBy(() -> adminMemberFacade.banMember(1L, "admin@test.com"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("자기 자신");

        assertThat(self.getUseStatus()).isEqualTo(Use.Y);
        verify(authService, never()).deleteRefreshToken("admin@test.com");
    }

    @Test
    @DisplayName("추방된 회원을 추방 해제하면 Use.Y로 복구되고 deletedAt이 초기화된다.")
    void unbanMember_restoresActiveAndClearsDeletedAt() {
        Member banned = member(2L, "user@test.com", "ROLE_USER", Use.X);
        given(memberRepository.findById(2L)).willReturn(Optional.of(banned));

        adminMemberFacade.unbanMember(2L);

        assertThat(banned.getUseStatus()).isEqualTo(Use.Y);
        assertThat(banned.getDeletedAt()).isNull();
    }

    @Test
    @DisplayName("추방 상태가 아닌 회원을 추방 해제하려 하면 IllegalStateException이 발생한다.")
    void unbanMember_notBanned_throwsIllegalState() {
        Member active = member(2L, "user@test.com", "ROLE_USER", Use.Y);
        given(memberRepository.findById(2L)).willReturn(Optional.of(active));

        assertThatThrownBy(() -> adminMemberFacade.unbanMember(2L))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("자기 자신의 관리자 권한을 ROLE_USER로 강등하려 하면 IllegalStateException이 발생한다.")
    void changeRole_selfDemote_throwsIllegalState() {
        Member self = member(1L, "admin@test.com", "ROLE_ADMIN", Use.Y);
        given(memberRepository.findById(1L)).willReturn(Optional.of(self));

        assertThatThrownBy(() -> adminMemberFacade.changeRole(1L, "ROLE_USER", "admin@test.com"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("자기 자신");

        assertThat(self.getRole()).isEqualTo("ROLE_ADMIN");
    }

    @Test
    @DisplayName("다른 관리자를 ROLE_USER로 강등하면 권한이 변경되고 Redis Refresh 토큰이 폐기된다.")
    void changeRole_demoteOtherAdmin_revokesRefreshToken() {
        Member otherAdmin = member(3L, "subadmin@test.com", "ROLE_ADMIN", Use.Y);
        given(memberRepository.findById(3L)).willReturn(Optional.of(otherAdmin));

        adminMemberFacade.changeRole(3L, "ROLE_USER", "admin@test.com");

        assertThat(otherAdmin.getRole()).isEqualTo("ROLE_USER");
        verify(authService).deleteRefreshToken("subadmin@test.com");
    }

    @Test
    @DisplayName("지원하지 않는 권한 값으로 변경하려 하면 IllegalArgumentException이 발생한다.")
    void changeRole_invalidRole_throwsIllegalArgument() {
        Member user = member(2L, "user@test.com", "ROLE_USER", Use.Y);
        given(memberRepository.findById(2L)).willReturn(Optional.of(user));

        assertThatThrownBy(() -> adminMemberFacade.changeRole(2L, "ROLE_SUPER", "admin@test.com"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("존재하지 않는 회원 ID로 추방 요청 시 EntityNotFoundException이 발생한다.")
    void banMember_notFound_throwsEntityNotFound() {
        given(memberRepository.findById(999L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> adminMemberFacade.banMember(999L, "admin@test.com"))
                .isInstanceOf(EntityNotFoundException.class);
    }
}
