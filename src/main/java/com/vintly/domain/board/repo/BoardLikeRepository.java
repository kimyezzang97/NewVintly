package com.vintly.domain.board.repo;

import com.vintly.domain.board.entity.Board;
import com.vintly.domain.board.entity.BoardLike;
import com.vintly.domain.member.entity.Member;

public interface BoardLikeRepository {

    void save(BoardLike boardLike);

    void insertIgnore(Long boardId, Long memberId);

    int countLikesByBoardId(Long boardId);

    boolean existsLikeByBoardIdAndMemberId(Long boardId, Long memberId);

    long deleteByBoardAndMember(Board board, Member member);

    void deleteAllLikesByBoard(Board board);

    // 탈퇴 회원이 누른 좋아요 전체 삭제
    void deleteAllByMember(Member member);
}
