package com.vintly.application.admin;

import com.vintly.application.board.BoardFacade;
import com.vintly.application.feed.FeedFacade;
import com.vintly.domain.board.entity.Board;
import com.vintly.domain.board.entity.BoardComment;
import com.vintly.domain.board.service.BoardCommentService;
import com.vintly.domain.board.service.BoardService;
import com.vintly.domain.feed.entity.Feed;
import com.vintly.domain.feed.entity.FeedComment;
import com.vintly.domain.feed.repo.FeedRepository;
import com.vintly.domain.report.ReportStatus;
import com.vintly.domain.report.ReportTargetType;
import com.vintly.domain.report.dto.ReportInfo;
import com.vintly.domain.report.entity.Report;
import com.vintly.domain.report.repo.ReportRepository;
import com.vintly.domain.vintagecomment.entity.VintageComment;
import com.vintly.domain.vintagecomment.service.VintageCommentService;
import com.vintly.interfaces.board.BoardCommentException;
import com.vintly.interfaces.board.BoardException;
import com.vintly.interfaces.vintagecomment.VintageCommentException;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Component
public class AdminReportFacade {

    private final ReportRepository reportRepository;
    private final BoardService boardService;
    private final BoardFacade boardFacade;
    private final BoardCommentService boardCommentService;
    private final VintageCommentService vintageCommentService;
    private final FeedRepository feedRepository;
    private final FeedFacade feedFacade;

    @Autowired
    public AdminReportFacade(
            ReportRepository reportRepository,
            BoardService boardService,
            BoardFacade boardFacade,
            BoardCommentService boardCommentService,
            VintageCommentService vintageCommentService,
            FeedRepository feedRepository,
            FeedFacade feedFacade
    ) {
        this.reportRepository = reportRepository;
        this.boardService = boardService;
        this.boardFacade = boardFacade;
        this.boardCommentService = boardCommentService;
        this.vintageCommentService = vintageCommentService;
        this.feedRepository = feedRepository;
        this.feedFacade = feedFacade;
    }

    public AdminReportFacade(
            ReportRepository reportRepository,
            BoardService boardService,
            BoardFacade boardFacade,
            BoardCommentService boardCommentService,
            VintageCommentService vintageCommentService
    ) {
        this(reportRepository, boardService, boardFacade, boardCommentService, vintageCommentService, null, null);
    }

    @Transactional(readOnly = true)
    public Page<ReportInfo.AdminSummary> getReportPage(
            ReportStatus status,
            ReportTargetType targetType,
            Pageable pageable
    ) {
        return reportRepository.findAdminReports(status, targetType, pageable);
    }

    @Transactional(readOnly = true)
    public ReportStatusCounts getStatusCounts() {
        return new ReportStatusCounts(
                reportRepository.countAll(),
                reportRepository.countByStatus(ReportStatus.PENDING),
                reportRepository.countByStatus(ReportStatus.ACCEPTED),
                reportRepository.countByStatus(ReportStatus.REJECTED)
        );
    }

    @Transactional(readOnly = true)
    public AdminReportDetail getReportDetail(Long reportId) {
        ReportInfo.AdminSummary report = reportRepository.findAdminReportById(reportId)
                .orElseThrow(() -> new EntityNotFoundException("해당 신고 내역을 찾을 수 없습니다."));
        TargetPreview target = loadTargetPreview(report.targetType(), report.targetId());
        return new AdminReportDetail(report, target);
    }

    /**
     * 신고 승인 처리 (PENDING → ACCEPTED).
     *
     * <p>{@code deleteTarget}이 {@code true}이면 신고된 원문(게시글 또는 댓글)을 같은 트랜잭션에서 함께 삭제한다.
     * 원문이 이미 삭제된 상태여도 신고 승인 자체는 멱등하게 완료된다.
     */
    @Transactional(rollbackFor = Exception.class)
    public void acceptReport(Long reportId, boolean deleteTarget) {
        Report report = reportRepository.findById(reportId)
                .orElseThrow(() -> new EntityNotFoundException("해당 신고 내역을 찾을 수 없습니다."));

        report.accept();

        if (deleteTarget) {
            deleteTargetContent(report.getTargetType(), report.getTargetId());
        }
    }

    /**
     * 신고 기각 처리 (PENDING → REJECTED).
     */
    @Transactional(rollbackFor = Exception.class)
    public void rejectReport(Long reportId) {
        Report report = reportRepository.findById(reportId)
                .orElseThrow(() -> new EntityNotFoundException("해당 신고 내역을 찾을 수 없습니다."));

        report.reject();
    }

    private void deleteTargetContent(ReportTargetType targetType, Long targetId) {
        switch (targetType) {
            case BOARD -> {
                try {
                    boardFacade.deleteBoardByAdmin(targetId);
                } catch (BoardException.BoardNotFoundException ignored) {
                    // 이미 삭제된 게시글이면 신고 승인만 유지한다
                }
            }
            case BOARD_COMMENT -> {
                try {
                    boardCommentService.deleteByAdmin(targetId);
                } catch (BoardCommentException.CommentNotFoundException ignored) {
                    // 이미 삭제된 댓글이면 신고 승인만 유지한다
                }
            }
            case VINTAGE_COMMENT -> {
                try {
                    vintageCommentService.deleteByAdmin(targetId);
                } catch (VintageCommentException.CommentNotFoundException ignored) {
                    // 이미 삭제된 댓글이면 신고 승인만 유지한다
                }
            }
            case FEED -> {
                try {
                    if (feedFacade != null) {
                        feedFacade.deleteFeedByAdmin(targetId);
                    }
                } catch (EntityNotFoundException ignored) {
                    // 이미 삭제된 피드면 신고 승인만 유지한다
                }
            }
            case FEED_COMMENT -> {
                try {
                    if (feedFacade != null) {
                        feedFacade.deleteCommentByAdmin(targetId);
                    }
                } catch (EntityNotFoundException ignored) {
                    // 이미 삭제된 피드 댓글이면 신고 승인만 유지한다
                }
            }
        }
    }

    private TargetPreview loadTargetPreview(ReportTargetType targetType, Long targetId) {
        return switch (targetType) {
            case BOARD -> boardService.findById(targetId)
                    .map(this::fromBoard)
                    .orElseGet(() -> TargetPreview.deleted(targetType));
            case BOARD_COMMENT -> boardCommentService.findById(targetId)
                    .map(this::fromBoardComment)
                    .orElseGet(() -> TargetPreview.deleted(targetType));
            case VINTAGE_COMMENT -> vintageCommentService.findById(targetId)
                    .map(this::fromVintageComment)
                    .orElseGet(() -> TargetPreview.deleted(targetType));
            case FEED -> feedRepository != null
                    ? feedRepository.findById(targetId)
                        .map(this::fromFeed)
                        .orElseGet(() -> TargetPreview.deleted(targetType))
                    : TargetPreview.deleted(targetType);
            case FEED_COMMENT -> feedRepository != null
                    ? feedRepository.findCommentById(targetId)
                        .map(this::fromFeedComment)
                        .orElseGet(() -> TargetPreview.deleted(targetType))
                    : TargetPreview.deleted(targetType);
        };
    }

    private TargetPreview fromFeed(Feed feed) {
        return new TargetPreview(
                true,
                ReportTargetType.FEED.getDescription(),
                feed.getAuthorNickname(),
                "피드 #" + feed.getFeedId(),
                feed.getContent(),
                feed.getCreatedAt(),
                "/admin/feeds/" + feed.getFeedId()
        );
    }

    private TargetPreview fromFeedComment(FeedComment comment) {
        Long feedId = null;
        try {
            feedId = comment.getFeed() != null ? comment.getFeed().getFeedId() : null;
        } catch (EntityNotFoundException ignored) {
            feedId = null;
        }
        String contextTitle = feedId != null ? "피드 #" + feedId + "의 댓글" : "피드 댓글";
        String adminLink = feedId != null ? "/admin/feeds/" + feedId : null;
        return new TargetPreview(
                true,
                ReportTargetType.FEED_COMMENT.getDescription(),
                comment.getAuthorNickname(),
                contextTitle,
                comment.getContent(),
                comment.getCreatedAt(),
                adminLink
        );
    }

    private TargetPreview fromBoard(Board board) {
        return new TargetPreview(
                true,
                ReportTargetType.BOARD.getDescription(),
                board.getAuthorNickname(),
                board.getTitle(),
                board.getContent(),
                board.getCreatedAt(),
                "/admin/boards/" + board.getBoardId()
        );
    }

    private TargetPreview fromBoardComment(BoardComment comment) {
        Long boardId = null;
        try {
            boardId = comment.getBoard() != null ? comment.getBoard().getBoardId() : null;
        } catch (EntityNotFoundException ignored) {
            boardId = null;
        }
        String contextTitle = boardId != null ? "게시글 #" + boardId + "의 댓글" : "게시판 댓글";
        String adminLink = boardId != null ? "/admin/boards/" + boardId : null;
        return new TargetPreview(
                true,
                ReportTargetType.BOARD_COMMENT.getDescription(),
                comment.getAuthorNickname(),
                contextTitle,
                comment.getContent(),
                comment.getCreatedAt(),
                adminLink
        );
    }

    private TargetPreview fromVintageComment(VintageComment comment) {
        Long vintageId = null;
        try {
            vintageId = comment.getVintage() != null ? comment.getVintage().getVintageId() : null;
        } catch (EntityNotFoundException ignored) {
            vintageId = null;
        }
        String contextTitle = vintageId != null ? "빈티지 매장 #" + vintageId + "의 댓글" : "매장 댓글";
        String adminLink = vintageId != null ? "/admin/vintages/" + vintageId : null;
        return new TargetPreview(
                true,
                ReportTargetType.VINTAGE_COMMENT.getDescription(),
                comment.getAuthorNickname(),
                contextTitle,
                comment.getContent(),
                comment.getCreatedAt(),
                adminLink
        );
    }

    public record ReportStatusCounts(long total, long pending, long accepted, long rejected) {}

    public record AdminReportDetail(ReportInfo.AdminSummary report, TargetPreview target) {}

    public record TargetPreview(
            boolean exists,
            String typeLabel,
            String authorNickname,
            String title,
            String content,
            LocalDateTime createdAt,
            String adminLink
    ) {
        public static TargetPreview deleted(ReportTargetType targetType) {
            return new TargetPreview(
                    false,
                    targetType.getDescription(),
                    null,
                    "이미 삭제된 콘텐츠입니다.",
                    null,
                    null,
                    null
            );
        }
    }
}
