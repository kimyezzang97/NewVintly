package com.vintly.domain.board.service;

import com.vintly.domain.block.service.MemberBlockService;
import com.vintly.domain.board.entity.Board;
import com.vintly.domain.board.entity.BoardComment;
import com.vintly.domain.board.repo.BoardCommentRepository;
import com.vintly.domain.board.repo.BoardRepository;
import com.vintly.domain.member.Use;
import com.vintly.domain.member.entity.Member;
import com.vintly.domain.member.repo.MemberRepository;
import com.vintly.interfaces.board.BoardCommentException;
import com.vintly.interfaces.board.BoardException;
import com.vintly.interfaces.member.MemberException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class BoardCommentServiceTest {

    @Mock private BoardCommentRepository boardCommentRepository;
    @Mock private BoardRepository boardRepository;
    @Mock private MemberRepository memberRepository;
    @Mock private MemberBlockService memberBlockService;

    @InjectMocks
    private BoardCommentService boardCommentService;

    @Test
    @DisplayName("board 삭제 시 해당 board의 모든 댓글이 삭제된다.")
    void shouldDeleteAllCommentsByBoardId() {
        boardCommentService.deleteAllByBoardId(1L);
        verify(boardCommentRepository).deleteAllByBoardId(1L);
    }

    @Test
    @DisplayName("존재하지 않는 게시글 ID에 댓글을 작성하면 BoardNotFoundException이 발생한다.")
    void create_throwsBoardNotFoundWhenBoardMissing() {
        given(boardRepository.findById(999L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> boardCommentService.create(999L, 1L, 0L, "댓글"))
                .isInstanceOf(BoardException.BoardNotFoundException.class);
    }

    @Test
    @DisplayName("다른 게시글 소속의 댓글을 수정하려 하면 CommentNotFoundException이 발생한다.")
    void update_throwsCommentNotFoundWhenBoardIdMismatches() {
        Member member = new Member(1L, "u@t.com", "pw", "nick", null, "ROLE_USER", Use.Y, null, null);
        Board realBoard = Board.create(member, "제목", "본문");
        ReflectionTestUtils.setField(realBoard, "boardId", 10L);
        BoardComment comment = BoardComment.createRoot(realBoard, member, "원본");

        given(memberRepository.findById(1L)).willReturn(Optional.of(member));
        given(boardCommentRepository.findById(5L)).willReturn(Optional.of(comment));

        assertThatThrownBy(() -> boardCommentService.update(99L, 5L, 1L, "수정"))
                .isInstanceOf(BoardCommentException.CommentNotFoundException.class);
    }

    @Test
    @DisplayName("탈퇴한 회원이 댓글 수정/삭제를 시도하면 MemberNotFoundException이 발생한다.")
    void updateAndDelete_throwMemberNotFoundWhenWithdrawn() {
        given(memberRepository.findById(999L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> boardCommentService.update(10L, 5L, 999L, "수정"))
                .isInstanceOf(MemberException.MemberNotFoundException.class);
        assertThatThrownBy(() -> boardCommentService.delete(10L, 5L, 999L))
                .isInstanceOf(MemberException.MemberNotFoundException.class);
    }

    @Test
    @DisplayName("관리자가 최상위 댓글을 삭제하면 소유자 검증 없이 대댓글까지 함께 삭제된다.")
    void deleteByAdmin_deletesRootAndRepliesWithoutOwnerCheck() {
        Member member = new Member(1L, "u@t.com", "pw", "nick", null, "ROLE_USER", Use.Y, null, null);
        Board board = Board.create(member, "제목", "본문");
        ReflectionTestUtils.setField(board, "boardId", 10L);
        BoardComment root = BoardComment.createRoot(board, member, "원본 댓글");
        ReflectionTestUtils.setField(root, "boardCommentId", 50L);

        given(boardCommentRepository.findById(50L)).willReturn(Optional.of(root));

        boardCommentService.deleteByAdmin(10L, 50L);

        verify(boardCommentRepository).deleteAllByParentId(50L);
        verify(boardCommentRepository).deleteById(50L);
    }

    @Test
    @DisplayName("관리자가 대댓글을 삭제하면 해당 대댓글만 삭제된다.")
    void deleteByAdmin_deletesOnlyReply() {
        Member member = new Member(1L, "u@t.com", "pw", "nick", null, "ROLE_USER", Use.Y, null, null);
        Board board = Board.create(member, "제목", "본문");
        ReflectionTestUtils.setField(board, "boardId", 10L);
        BoardComment reply = BoardComment.createReply(board, member, 50L, "대댓글");
        ReflectionTestUtils.setField(reply, "boardCommentId", 51L);

        given(boardCommentRepository.findById(51L)).willReturn(Optional.of(reply));

        boardCommentService.deleteByAdmin(10L, 51L);

        verify(boardCommentRepository, never()).deleteAllByParentId(anyLong());
        verify(boardCommentRepository).deleteById(51L);
    }

    @Test
    @DisplayName("관리자 댓글 삭제 시 게시글 ID가 다르면 CommentNotFoundException이 발생한다.")
    void deleteByAdmin_throwsWhenBoardIdMismatches() {
        Member member = new Member(1L, "u@t.com", "pw", "nick", null, "ROLE_USER", Use.Y, null, null);
        Board otherBoard = Board.create(member, "다른 글", "본문");
        ReflectionTestUtils.setField(otherBoard, "boardId", 99L);
        BoardComment root = BoardComment.createRoot(otherBoard, member, "원본 댓글");
        ReflectionTestUtils.setField(root, "boardCommentId", 50L);

        given(boardCommentRepository.findById(50L)).willReturn(Optional.of(root));

        assertThatThrownBy(() -> boardCommentService.deleteByAdmin(10L, 50L))
                .isInstanceOf(BoardCommentException.CommentNotFoundException.class);
        verify(boardCommentRepository, never()).deleteById(anyLong());
    }
}
