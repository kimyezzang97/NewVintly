package com.vintly.domain.board.service;

import com.vintly.domain.board.entity.Board;
import com.vintly.domain.board.repo.BoardLikeRepository;
import com.vintly.domain.board.repo.BoardRepository;
import com.vintly.domain.member.repo.MemberRepository;
import com.vintly.infra.util.SecurityUtil;
import com.vintly.interfaces.board.BoardException;
import com.vintly.interfaces.board.BoardLikeResponse;
import com.vintly.interfaces.member.MemberException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class BoardLikeService {

    private final BoardLikeRepository boardLikeRepository;
    private final BoardRepository boardRepository;
    private final MemberRepository memberRepository;

    @Transactional(rollbackFor = Exception.class)
    public BoardLikeResponse.BoardLike like(Long boardId) {
        Long memberId = SecurityUtil.getCurrentMemberId();

        boardRepository.findById(boardId)
                .orElseThrow(BoardException.BoardNotFoundException::new);
        memberRepository.findById(memberId)
                .orElseThrow(MemberException.MemberNotFoundException::new);

        // INSERT IGNORE로 동시 중복 좋아요 요청도 rollback-only 오염 없이 멱등 처리한다.
        boardLikeRepository.insertIgnore(boardId, memberId);

        long count = boardLikeRepository.countLikesByBoardId(boardId);
        return new BoardLikeResponse.BoardLike(true, count);
    }

    @Transactional(rollbackFor = Exception.class)
    public BoardLikeResponse.BoardLike unlike(Long boardId) {
        Board board = boardRepository.findById(boardId)
                .orElseThrow(BoardException.BoardNotFoundException::new);
        var member = memberRepository.findById(SecurityUtil.getCurrentMemberId())
                .orElseThrow(MemberException.MemberNotFoundException::new);

        boardLikeRepository.deleteByBoardAndMember(board, member);

        long count = boardLikeRepository.countLikesByBoardId(boardId);
        return new BoardLikeResponse.BoardLike(false, count);
    }

    @Transactional(readOnly = true)
    public BoardLikeResponse.BoardLike getStatus(Long boardId) {
        return getStatusForMember(boardId, SecurityUtil.getCurrentMemberId());
    }

    @Transactional(readOnly = true)
    public BoardLikeResponse.BoardLike getStatusForMember(Long boardId, Long memberId) {
        boolean liked = memberId != null && boardLikeRepository.existsLikeByBoardIdAndMemberId(boardId, memberId);
        long count = boardLikeRepository.countLikesByBoardId(boardId);
        return new BoardLikeResponse.BoardLike(liked, count);
    }

    @Transactional(readOnly = true)
    public int countLikesByBoardId(Long boardId) {
        return boardLikeRepository.countLikesByBoardId(boardId);
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteAllLikesByBoard(Board board) {
        boardLikeRepository.deleteAllLikesByBoard(board);
    }
}
