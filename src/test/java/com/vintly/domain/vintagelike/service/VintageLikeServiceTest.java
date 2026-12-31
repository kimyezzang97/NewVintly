package com.vintly.domain.vintagelike.service;

import com.vintly.domain.member.Use;
import com.vintly.domain.member.entity.Member;
import com.vintly.domain.member.repo.MemberRepository;
import com.vintly.domain.member.service.CustomUserDetails;
import com.vintly.domain.vintage.entity.Vintage;
import com.vintly.domain.vintage.repo.VintageRepository;
import com.vintly.domain.vintagelike.repo.VintageLikeRepository;
import com.vintly.interfaces.vintagelike.VintageLikeResponse;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class VintageLikeServiceTest {

    @Mock private VintageLikeRepository vintageLikeRepository;
    @Mock private VintageRepository vintageRepository;
    @Mock private MemberRepository memberRepository;

    @InjectMocks
    private VintageLikeService vintageLikeService;

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("존재하지 않는 빈티지 매장 ID에 좋아요를 누르면 EntityNotFoundException이 발생한다.")
    void like_throwsEntityNotFoundWhenVintageDoesNotExist() {
        // Arrange
        authenticate(1L, "user@test.local");
        given(vintageRepository.findBasicInfoById(999L)).willReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> vintageLikeService.like(999L))
                .isInstanceOf(EntityNotFoundException.class);
        verify(vintageLikeRepository, never()).insertIgnore(anyLong(), anyLong());
    }

    @Test
    @DisplayName("존재하는 빈티지 매장에 좋아요를 누르면 INSERT IGNORE로 멱등 저장하고 최신 좋아요 수를 반환한다.")
    void like_insertsIdempotentlyAndReturnsCount() {
        // Arrange
        Member member = new Member(1L, "user@test.local", "pw", "nick", "123456", "ROLE_USER", Use.Y, null, null);
        Vintage vintage = Vintage.create("매장", "서울", "마포구", "연남동",
                new BigDecimal("37.566500"), new BigDecimal("126.978000"), null);
        authenticate(1L, "user@test.local");
        given(vintageRepository.findBasicInfoById(10L)).willReturn(Optional.of(vintage));
        given(memberRepository.findById(1L)).willReturn(Optional.of(member));
        given(vintageLikeRepository.countLikesByVintageId(10L)).willReturn(5);

        // Act
        VintageLikeResponse.VintageLike response = vintageLikeService.like(10L);

        // Assert
        verify(vintageLikeRepository).insertIgnore(10L, 1L);
        assertThat(response.liked()).isTrue();
        assertThat(response.likeCount()).isEqualTo(5L);
    }

    @Test
    @DisplayName("존재하지 않는 빈티지 매장 ID에 좋아요 취소를 요청하면 EntityNotFoundException이 발생한다.")
    void unlike_throwsEntityNotFoundWhenVintageDoesNotExist() {
        // Arrange
        authenticate(1L, "user@test.local");
        given(vintageRepository.findBasicInfoById(999L)).willReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> vintageLikeService.unlike(999L))
                .isInstanceOf(EntityNotFoundException.class);
    }

    @Test
    @DisplayName("로그인한 사용자가 좋아요한 빈티지 매장 ID 목록을 조회한다.")
    void getMyLikedVintageIds_returnsLikedIdsForCurrentMember() {
        // Arrange
        authenticate(7L, "user@test.local");
        given(vintageLikeRepository.findLikedVintageIdsByMemberId(7L)).willReturn(List.of(12L, 5L, 1L));

        // Act
        List<Long> result = vintageLikeService.getMyLikedVintageIds();

        // Assert
        assertThat(result).containsExactly(12L, 5L, 1L);
        verify(vintageLikeRepository).findLikedVintageIdsByMemberId(7L);
    }

    private void authenticate(Long memberId, String email) {
        Member member = new Member(memberId, email, "pw", "nick", "123456", "ROLE_USER", Use.Y, null, null);
        CustomUserDetails principal = new CustomUserDetails(member);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }
}
