package com.vintly.domain.board.service;

import com.vintly.domain.board.entity.Board;
import com.vintly.domain.board.repo.BoardLikeRepository;
import com.vintly.domain.board.repo.BoardRepository;
import com.vintly.domain.member.Use;
import com.vintly.domain.member.entity.Member;
import com.vintly.domain.member.repo.MemberRepository;
import com.vintly.domain.member.service.CustomUserDetails;
import com.vintly.interfaces.board.BoardException;
import com.vintly.interfaces.board.BoardLikeResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class BoardLikeServiceTest {

    @Mock private BoardLikeRepository boardLikeRepository;
    @Mock private BoardRepository boardRepository;
    @Mock private MemberRepository memberRepository;

    @InjectMocks
    private BoardLikeService boardLikeService;

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("존재하지 않는 게시글 ID에 좋아요를 누르면 BoardNotFoundException이 발생한다.")
    void like_throwsBoardNotFoundWhenBoardDoesNotExist() {
        // Arrange
        authenticate(1L, "user@test.local");
        given(boardRepository.findById(999L)).willReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> boardLikeService.like(999L))
                .isInstanceOf(BoardException.BoardNotFoundException.class);
        verify(boardLikeRepository, never()).insertIgnore(anyLong(), anyLong());
    }

    @Test
    @DisplayName("존재하는 게시글에 좋아요를 누르면 INSERT IGNORE로 멱등 저장하고 최신 좋아요 수를 반환한다.")
    void like_insertsIdempotentlyAndReturnsCount() {
        // Arrange
        Member member = new Member(1L, "user@test.local", "pw", "nick", "123456", "ROLE_USER", Use.Y, null, null);
        Board board = Board.create(member, "제목", "본문");
        authenticate(1L, "user@test.local");
        given(boardRepository.findById(10L)).willReturn(Optional.of(board));
        given(memberRepository.findById(1L)).willReturn(Optional.of(member));
        given(boardLikeRepository.countLikesByBoardId(10L)).willReturn(3);

        // Act
        BoardLikeResponse.BoardLike response = boardLikeService.like(10L);

        // Assert
        verify(boardLikeRepository).insertIgnore(10L, 1L);
        assertThat(response.liked()).isTrue();
        assertThat(response.likeCount()).isEqualTo(3L);
    }

    @Test
    @DisplayName("존재하지 않는 게시글 ID에 좋아요 취소를 요청하면 BoardNotFoundException이 발생한다.")
    void unlike_throwsBoardNotFoundWhenBoardDoesNotExist() {
        // Arrange
        authenticate(1L, "user@test.local");
        given(boardRepository.findById(999L)).willReturn(Optional.empty());

        // Act & Assert
        assertThatThrownBy(() -> boardLikeService.unlike(999L))
                .isInstanceOf(BoardException.BoardNotFoundException.class);
    }

    private void authenticate(Long memberId, String email) {
        Member member = new Member(memberId, email, "pw", "nick", "123456", "ROLE_USER", Use.Y, null, null);
        CustomUserDetails principal = new CustomUserDetails(member);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }
}
