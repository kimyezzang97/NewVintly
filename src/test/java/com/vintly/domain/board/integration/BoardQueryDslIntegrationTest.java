package com.vintly.domain.board.integration;

import com.vintly.TestContainerConfig;
import com.vintly.domain.board.dto.BoardInfo;
import com.vintly.domain.board.entity.Board;
import com.vintly.domain.board.entity.BoardComment;
import com.vintly.domain.board.entity.BoardImg;
import com.vintly.domain.board.entity.BoardLike;
import com.vintly.domain.board.repo.BoardCommentRepository;
import com.vintly.domain.board.repo.BoardImgRepository;
import com.vintly.domain.board.repo.BoardLikeRepository;
import com.vintly.domain.board.repo.BoardRepository;
import com.vintly.domain.board.service.BoardService;
import com.vintly.domain.member.Use;
import com.vintly.domain.member.entity.Member;
import com.vintly.domain.member.repo.MemberRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class BoardQueryDslIntegrationTest extends TestContainerConfig {

    @Autowired private BoardService boardService;
    @Autowired private BoardRepository boardRepository;
    @Autowired private BoardLikeRepository boardLikeRepository;
    @Autowired private BoardCommentRepository boardCommentRepository;
    @Autowired private BoardImgRepository boardImgRepository;
    @Autowired private MemberRepository memberRepository;
    @Autowired private EntityManager entityManager;

    @Test
    @DisplayName("게시글 목록 조회 시 좋아요 2개·댓글 3개가 카테시안 곱으로 뻥튀기되지 않고 정확히 2·3으로 집계된다.")
    void findBoardList_countsDistinctLikesAndComments() {
        // Arrange
        Member writer = memberRepository.save(member("q-writer@test.local", "qWriter"));
        Member liker1 = memberRepository.save(member("q-liker1@test.local", "qLiker1"));
        Member liker2 = memberRepository.save(member("q-liker2@test.local", "qLiker2"));

        Board board = boardRepository.save(Board.create(writer, "집계 테스트 글", "본문"));
        boardLikeRepository.save(BoardLike.create(board, liker1));
        boardLikeRepository.save(BoardLike.create(board, liker2));

        boardCommentRepository.save(BoardComment.createRoot(board, writer, "댓글 1"));
        boardCommentRepository.save(BoardComment.createRoot(board, liker1, "댓글 2"));
        boardCommentRepository.save(BoardComment.createRoot(board, liker2, "댓글 3"));

        boardImgRepository.saveAll(List.of(
                BoardImg.create(board, "https://vintly.co.kr/images/board/thumb.jpg", 1),
                BoardImg.create(board, "https://vintly.co.kr/images/board/second.jpg", 2)
        ));

        entityManager.flush();
        entityManager.clear();

        // Act
        BoardInfo.BoardSummary summary = boardService.getBoardList("집계 테스트 글", PageRequest.of(0, 10), List.of())
                .getContent().stream()
                .filter(b -> b.boardId().equals(board.getBoardId()))
                .findFirst()
                .orElseThrow();

        // Assert
        assertThat(summary.likeCount()).isEqualTo(2L);
        assertThat(summary.commentCount()).isEqualTo(3L);
        assertThat(summary.thumbnailPath()).isEqualTo("https://vintly.co.kr/images/board/thumb.jpg");
    }

    private Member member(String email, String nickname) {
        return new Member(null, email, "encodedPw", nickname, "123456", "ROLE_USER", Use.Y, null, null);
    }
}
