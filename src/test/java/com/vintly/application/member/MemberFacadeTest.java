package com.vintly.application.member;

import com.vintly.domain.auth.service.AuthService;
import com.vintly.domain.event.MemberEventPublisher;
import com.vintly.domain.img.service.ImgService;
import com.vintly.domain.member.Use;
import com.vintly.domain.member.entity.Member;
import com.vintly.domain.member.service.MemberService;
import com.vintly.interfaces.member.MemberException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class MemberFacadeTest {

    private static final String EMAIL = "test@example.com";

    @Mock
    private MemberService memberService;

    @Mock
    private MemberEventPublisher memberEventPublisher;

    @Mock
    private AuthService authService;

    @Mock
    private ImgService imgService;

    @InjectMocks
    private MemberFacade memberFacade;

    @AfterEach
    void tearDown() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    @DisplayName("회원 탈퇴 시 회원 삭제 후 refresh 토큰과 기존 프로필 이미지 파일까지 정리한다.")
    void withdrawMemberDeletesMemberAndRefreshToken() {
        // Arrange
        TransactionSynchronizationManager.initSynchronization();
        Member member = new Member(1L, EMAIL, "encoded", "nickname",
                "code", "ROLE_USER", Use.Y, null, null);
        member.updateProfileImgPath("https://vintly.co.kr/images/profile/old.jpg");
        Mockito.when(memberService.findByEmail(EMAIL)).thenReturn(Optional.of(member));

        // Act
        memberFacade.withdrawMember(EMAIL, "password");

        // Assert
        InOrder inOrder = Mockito.inOrder(memberService, authService);
        inOrder.verify(memberService).withdrawMember(member, "password");
        inOrder.verify(authService).deleteRefreshToken(EMAIL);
        verify(imgService, never()).deleteImgList(ArgumentMatchers.anyList());

        triggerAfterCommit();
        verify(imgService).deleteImgList(List.of("https://vintly.co.kr/images/profile/old.jpg"));
    }

    @Test
    @DisplayName("존재하지 않는 회원이 탈퇴를 요청하면 MemberNotFoundException이 발생한다.")
    void withdrawMemberThrowsWhenMemberNotFound() {
        // Arrange
        Mockito.when(memberService.findByEmail(EMAIL)).thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(
                MemberException.MemberNotFoundException.class,
                () -> memberFacade.withdrawMember(EMAIL, "password")
        );
        verify(authService, never()).deleteRefreshToken(ArgumentMatchers.any());
    }

    @Test
    @DisplayName("비밀번호 변경 시 비밀번호를 갱신한 뒤 기존 refresh 토큰을 폐기한다.")
    void changePasswordUpdatesPasswordAndRevokesRefreshToken() {
        // Act
        memberFacade.changePassword(EMAIL, "oldPw123!", "newPw123!");

        // Assert
        InOrder inOrder = Mockito.inOrder(memberService, authService);
        inOrder.verify(memberService).updatePassword(EMAIL, "oldPw123!", "newPw123!");
        inOrder.verify(authService).deleteRefreshToken(EMAIL);
    }

    @Test
    @DisplayName("프로필 사진 변경 시 새 이미지를 업로드하고 커밋 후 기존 이미지 파일을 삭제한다.")
    void updateProfileImageUploadsNewAndDeletesOldAfterCommit() {
        // Arrange
        TransactionSynchronizationManager.initSynchronization();
        Member member = new Member(1L, EMAIL, "encoded", "nickname",
                null, "ROLE_USER", Use.Y, null, null);
        member.updateProfileImgPath("https://vintly.co.kr/images/profile/old.jpg");
        MockMultipartFile file = new MockMultipartFile("image", "avatar.jpg", "image/jpeg", new byte[]{1, 2, 3});

        Mockito.when(memberService.findByEmail(EMAIL)).thenReturn(Optional.of(member));
        Mockito.when(imgService.uploadImgList(List.of(file), "profile"))
                .thenReturn(List.of("https://vintly.co.kr/images/profile/new.jpg"));

        // Act
        String result = memberFacade.updateProfileImage(EMAIL, file);

        // Assert
        assertThat(result).isEqualTo("https://vintly.co.kr/images/profile/new.jpg");
        assertThat(member.getProfileImgPath()).isEqualTo("https://vintly.co.kr/images/profile/new.jpg");
        verify(imgService, never()).deleteImgList(ArgumentMatchers.anyList());

        triggerAfterCommit();
        verify(imgService).deleteImgList(List.of("https://vintly.co.kr/images/profile/old.jpg"));
    }

    @Test
    @DisplayName("프로필 사진이 비어 있으면 예외를 던지고 업로드를 수행하지 않는다.")
    void updateProfileImageRejectsEmptyFile() {
        MockMultipartFile empty = new MockMultipartFile("image", "empty.jpg", "image/jpeg", new byte[0]);
        assertThatThrownBy(() -> memberFacade.updateProfileImage(EMAIL, empty))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("프로필 사진");
        verify(imgService, never()).uploadImgList(ArgumentMatchers.anyList(), ArgumentMatchers.anyString());
    }

    @Test
    @DisplayName("프로필 사진 삭제 시 경로를 null로 초기화하고 커밋 후 기존 이미지 파일을 삭제한다.")
    void deleteProfileImageClearsPathAndDeletesFileAfterCommit() {
        // Arrange
        TransactionSynchronizationManager.initSynchronization();
        Member member = new Member(1L, EMAIL, "encoded", "nickname",
                null, "ROLE_USER", Use.Y, null, null);
        member.updateProfileImgPath("https://vintly.co.kr/images/profile/old.jpg");
        Mockito.when(memberService.findByEmail(EMAIL)).thenReturn(Optional.of(member));

        // Act
        memberFacade.deleteProfileImage(EMAIL);

        // Assert
        assertThat(member.getProfileImgPath()).isNull();
        verify(imgService, never()).deleteImgList(ArgumentMatchers.anyList());

        triggerAfterCommit();
        verify(imgService).deleteImgList(List.of("https://vintly.co.kr/images/profile/old.jpg"));
    }

    private void triggerAfterCommit() {
        for (TransactionSynchronization sync : TransactionSynchronizationManager.getSynchronizations()) {
            sync.afterCommit();
        }
        for (TransactionSynchronization sync : TransactionSynchronizationManager.getSynchronizations()) {
            sync.afterCompletion(TransactionSynchronization.STATUS_COMMITTED);
        }
    }
}
