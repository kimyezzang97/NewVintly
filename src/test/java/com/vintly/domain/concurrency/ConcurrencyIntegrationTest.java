package com.vintly.domain.concurrency;

import com.vintly.TestContainerConfig;
import com.vintly.domain.block.service.MemberBlockService;
import com.vintly.domain.board.entity.Board;
import com.vintly.domain.board.repo.BoardRepository;
import com.vintly.domain.board.service.BoardLikeService;
import com.vintly.domain.member.Use;
import com.vintly.domain.member.entity.Member;
import com.vintly.domain.member.repo.MemberRepository;
import com.vintly.domain.member.service.CustomUserDetails;
import com.vintly.domain.member.service.MemberService;
import com.vintly.domain.vintage.entity.Vintage;
import com.vintly.domain.vintage.repo.VintageRepository;
import com.vintly.domain.vintagelike.service.VintageLikeService;
import com.vintly.interfaces.member.MemberException;
import com.vintly.interfaces.member.MemberRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 실제 스프링 트랜잭션 프록시 + MariaDB 유니크 제약 환경에서 동시 중복 요청을 검증한다.
 *
 * 클래스에 @Transactional을 붙이지 않아 각 스레드가 독립 트랜잭션으로 실제 커밋을 수행한다.
 */
@SpringBootTest
@ActiveProfiles("test")
class ConcurrencyIntegrationTest extends TestContainerConfig {

    @Autowired private MemberBlockService memberBlockService;
    @Autowired private BoardLikeService boardLikeService;
    @Autowired private VintageLikeService vintageLikeService;
    @Autowired private MemberService memberService;
    @Autowired private MemberRepository memberRepository;
    @Autowired private BoardRepository boardRepository;
    @Autowired private VintageRepository vintageRepository;
    @Autowired private JdbcTemplate jdbcTemplate;

    private final List<Long> createdMemberIds = new ArrayList<>();
    private final List<Long> createdBoardIds = new ArrayList<>();
    private final List<Long> createdVintageIds = new ArrayList<>();

    @AfterEach
    void cleanUp() {
        SecurityContextHolder.clearContext();
        for (Long memberId : createdMemberIds) {
            jdbcTemplate.update("DELETE FROM member_block WHERE blocker_id = ? OR blocked_id = ?", memberId, memberId);
            jdbcTemplate.update("DELETE FROM board_like WHERE member_id = ?", memberId);
            jdbcTemplate.update("DELETE FROM vintage_like WHERE member_id = ?", memberId);
        }
        for (Long boardId : createdBoardIds) {
            jdbcTemplate.update("DELETE FROM board_like WHERE board_id = ?", boardId);
            jdbcTemplate.update("DELETE FROM board WHERE board_id = ?", boardId);
        }
        for (Long vintageId : createdVintageIds) {
            jdbcTemplate.update("DELETE FROM vintage_like WHERE vintage_id = ?", vintageId);
            jdbcTemplate.update("DELETE FROM vintage WHERE vintage_id = ?", vintageId);
        }
        for (Long memberId : createdMemberIds) {
            jdbcTemplate.update("DELETE FROM member WHERE member_id = ?", memberId);
        }
        jdbcTemplate.update("DELETE FROM member WHERE email = ?", "cc-race@test.local");
        createdMemberIds.clear();
        createdBoardIds.clear();
        createdVintageIds.clear();
    }

    @Test
    @DisplayName("동시 중복 차단 요청 시 UnexpectedRollbackException 없이 모두 성공하고 1건만 저장된다.")
    void concurrentBlock_succeedsIdempotentlyWithoutUnexpectedRollback() throws Exception {
        // Arrange
        Member blocker = saveMember("cc-blocker@test.local", "ccBlocker");
        Member blocked = saveMember("cc-blocked@test.local", "ccBlocked");

        // Act — 2개 스레드 동시 차단
        runConcurrently(2, () -> memberBlockService.block(blocker.getMemberId(), blocked.getMemberId()));

        // Assert
        Long count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM member_block WHERE blocker_id = ? AND blocked_id = ?",
                Long.class, blocker.getMemberId(), blocked.getMemberId());
        assertThat(count).isEqualTo(1L);
    }

    @Test
    @DisplayName("동시 중복 게시글 좋아요 요청 시 예외 없이 모두 성공하고 1건만 저장된다.")
    void concurrentBoardLike_succeedsIdempotently() throws Exception {
        // Arrange
        Member member = saveMember("cc-blike@test.local", "ccBlike");
        Board board = boardRepository.save(Board.create(member, "동시성 글", "본문"));
        createdBoardIds.add(board.getBoardId());

        // Act
        runConcurrently(2, () -> {
            authenticate(member);
            try {
                boardLikeService.like(board.getBoardId());
            } finally {
                SecurityContextHolder.clearContext();
            }
        });

        // Assert
        Long count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM board_like WHERE board_id = ? AND member_id = ?",
                Long.class, board.getBoardId(), member.getMemberId());
        assertThat(count).isEqualTo(1L);
    }

    @Test
    @DisplayName("동시 중복 빈티지 좋아요 요청 시 예외 없이 모두 성공하고 1건만 저장된다.")
    void concurrentVintageLike_succeedsIdempotently() throws Exception {
        // Arrange
        Member member = saveMember("cc-vlike@test.local", "ccVlike");
        Vintage vintage = vintageRepository.save(Vintage.create(
                "동시성 매장", "서울특별시", "마포구", "연남동",
                new BigDecimal("37.566500"), new BigDecimal("126.978000"), null));
        createdVintageIds.add(vintage.getVintageId());

        // Act
        runConcurrently(2, () -> {
            authenticate(member);
            try {
                vintageLikeService.like(vintage.getVintageId());
            } finally {
                SecurityContextHolder.clearContext();
            }
        });

        // Assert
        Long count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM vintage_like WHERE vintage_id = ? AND member_id = ?",
                Long.class, vintage.getVintageId(), member.getMemberId());
        assertThat(count).isEqualTo(1L);
    }

    @Test
    @DisplayName("동일 이메일 동시 회원가입 시 DB 유니크 제약에 의해 1명만 생성되고 나머지는 409 예외로 거부된다.")
    void concurrentJoin_allowsOnlyOneAndRejectsDuplicateWith409() throws Exception {
        // Arrange
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Throwable>> futures = new ArrayList<>();

        for (int i = 0; i < 2; i++) {
            final int idx = i;
            futures.add(pool.submit(() -> {
                ready.countDown();
                start.await();
                try {
                    memberService.createMember(new MemberRequest.JoinMember(
                            "ccRace" + idx, "cc-race@test.local", "Passw0rd!1"));
                    return null;
                } catch (Throwable t) {
                    return t;
                }
            }));
        }

        ready.await();
        start.countDown();

        int successCount = 0;
        int conflictCount = 0;
        for (Future<Throwable> future : futures) {
            Throwable err = future.get();
            if (err == null) {
                successCount++;
            } else if (err instanceof MemberException.ConflictMemberException
                    || err instanceof MemberException.PendingEmailVerificationException) {
                conflictCount++;
            } else {
                pool.shutdownNow();
                throw new AssertionError("예상치 못한 예외 발생", err);
            }
        }
        pool.shutdown();

        // Assert
        assertThat(successCount).isEqualTo(1);
        assertThat(conflictCount).isEqualTo(1);
        Long dbCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM member WHERE email = ?", Long.class, "cc-race@test.local");
        assertThat(dbCount).isEqualTo(1L);
    }

    private Member saveMember(String email, String nickname) {
        Member saved = memberRepository.save(new Member(
                null, email, "encodedPw", nickname, "123456", "ROLE_USER", Use.Y, null, null));
        createdMemberIds.add(saved.getMemberId());
        return saved;
    }

    private void authenticate(Member member) {
        CustomUserDetails principal = new CustomUserDetails(member);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }

    private void runConcurrently(int threads, Runnable action) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<?>> futures = new ArrayList<>();

        for (int i = 0; i < threads; i++) {
            futures.add(pool.submit(() -> {
                ready.countDown();
                try {
                    start.await();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new RuntimeException(e);
                }
                action.run();
            }));
        }

        ready.await();
        start.countDown();
        try {
            for (Future<?> future : futures) {
                future.get();
            }
        } finally {
            pool.shutdown();
        }
    }
}
