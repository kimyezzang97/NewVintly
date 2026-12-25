package com.vintly.application.admin;

import com.vintly.application.board.BoardFacade;
import com.vintly.domain.board.entity.Board;
import com.vintly.domain.board.entity.BoardComment;
import com.vintly.domain.board.service.BoardCommentService;
import com.vintly.domain.board.service.BoardService;
import com.vintly.domain.member.Use;
import com.vintly.domain.member.entity.Member;
import com.vintly.domain.report.ReportReason;
import com.vintly.domain.report.ReportStatus;
import com.vintly.domain.report.ReportTargetType;
import com.vintly.domain.report.dto.ReportInfo;
import com.vintly.domain.report.entity.Report;
import com.vintly.domain.report.repo.ReportRepository;
import com.vintly.domain.vintage.entity.Vintage;
import com.vintly.domain.vintagecomment.entity.VintageComment;
import com.vintly.domain.vintagecomment.service.VintageCommentService;
import com.vintly.interfaces.board.BoardException;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class AdminReportFacadeTest {

    @Mock private ReportRepository reportRepository;
    @Mock private BoardService boardService;
    @Mock private BoardFacade boardFacade;
    @Mock private BoardCommentService boardCommentService;
    @Mock private VintageCommentService vintageCommentService;

    @InjectMocks
    private AdminReportFacade adminReportFacade;

    private Member member(Long id, String nickname) {
        return new Member(id, nickname + "@test.com", "pw", nickname, null, "ROLE_USER", Use.Y, null, null);
    }

    @Test
    @DisplayName("신고 상세 조회 시 게시글 원문이 존재하면 제목·본문·관리자 링크를 담아 반환한다.")
    void getReportDetail_boardExists_returnsPreview() {
        ReportInfo.AdminSummary summary = new ReportInfo.AdminSummary(
                1L, 10L, "신고자", "r@test.com", ReportTargetType.BOARD, 55L,
                ReportReason.ABUSE, "욕설 포함", ReportStatus.PENDING,
                LocalDateTime.of(2026, 12, 25, 10, 0), LocalDateTime.of(2026, 12, 25, 10, 0));
        Board board = Board.create(member(20L, "작성자"), "문제의 글", "문제의 본문입니다.");
        ReflectionTestUtils.setField(board, "boardId", 55L);

        given(reportRepository.findAdminReportById(1L)).willReturn(Optional.of(summary));
        given(boardService.findById(55L)).willReturn(Optional.of(board));

        AdminReportFacade.AdminReportDetail detail = adminReportFacade.getReportDetail(1L);

        assertThat(detail.target().exists()).isTrue();
        assertThat(detail.target().title()).isEqualTo("문제의 글");
        assertThat(detail.target().content()).isEqualTo("문제의 본문입니다.");
        assertThat(detail.target().adminLink()).isEqualTo("/admin/boards/55");
    }

    @Test
    @DisplayName("신고 상세 조회 시 대상 매장 댓글이 존재하면 매장 상세 링크와 댓글 본문을 반환한다.")
    void getReportDetail_vintageCommentExists_returnsPreviewWithVintageLink() {
        ReportInfo.AdminSummary summary = new ReportInfo.AdminSummary(
                2L, null, null, null, ReportTargetType.VINTAGE_COMMENT, 77L,
                ReportReason.SPAM, null, ReportStatus.PENDING,
                LocalDateTime.of(2026, 12, 25, 10, 0), LocalDateTime.of(2026, 12, 25, 10, 0));
        Vintage vintage = Vintage.create("연남 빈티지", "서울", "마포구", "연남동 1",
                new BigDecimal("37.5"), new BigDecimal("126.9"), 1L);
        ReflectionTestUtils.setField(vintage, "vintageId", 12L);
        VintageComment comment = VintageComment.createRoot(vintage, member(20L, "스패머"), "광고 링크 클릭!");
        ReflectionTestUtils.setField(comment, "vintageCommentId", 77L);

        given(reportRepository.findAdminReportById(2L)).willReturn(Optional.of(summary));
        given(vintageCommentService.findById(77L)).willReturn(Optional.of(comment));

        AdminReportFacade.AdminReportDetail detail = adminReportFacade.getReportDetail(2L);

        assertThat(detail.target().exists()).isTrue();
        assertThat(detail.target().content()).isEqualTo("광고 링크 클릭!");
        assertThat(detail.target().adminLink()).isEqualTo("/admin/vintages/12");
    }

    @Test
    @DisplayName("신고 대상 콘텐츠가 이미 삭제된 경우 exists=false 안내 프리뷰를 반환한다.")
    void getReportDetail_deletedTarget_returnsDeletedPreview() {
        ReportInfo.AdminSummary summary = new ReportInfo.AdminSummary(
                3L, 10L, "신고자", "r@test.com", ReportTargetType.BOARD_COMMENT, 999L,
                ReportReason.FLOOD, null, ReportStatus.PENDING,
                LocalDateTime.of(2026, 12, 25, 10, 0), LocalDateTime.of(2026, 12, 25, 10, 0));

        given(reportRepository.findAdminReportById(3L)).willReturn(Optional.of(summary));
        given(boardCommentService.findById(999L)).willReturn(Optional.empty());

        AdminReportFacade.AdminReportDetail detail = adminReportFacade.getReportDetail(3L);

        assertThat(detail.target().exists()).isFalse();
        assertThat(detail.target().title()).contains("이미 삭제된");
    }

    @Test
    @DisplayName("신고 승인(deleteTarget=true) 시 상태를 ACCEPTED로 변경하고 대상 게시글을 삭제한다.")
    void acceptReport_withDeleteTarget_deletesBoardAndAccepts() {
        Report report = Report.create(member(1L, "신고자"), ReportTargetType.BOARD, 55L, ReportReason.ABUSE, null);
        given(reportRepository.findById(1L)).willReturn(Optional.of(report));

        adminReportFacade.acceptReport(1L, true);

        assertThat(report.getStatus()).isEqualTo(ReportStatus.ACCEPTED);
        verify(boardFacade).deleteBoardByAdmin(55L);
    }

    @Test
    @DisplayName("신고 승인(deleteTarget=false) 시 대상 콘텐츠는 삭제하지 않고 상태만 ACCEPTED로 변경한다.")
    void acceptReport_withoutDeleteTarget_onlyAccepts() {
        Report report = Report.create(member(1L, "신고자"), ReportTargetType.BOARD_COMMENT, 88L, ReportReason.ETC, null);
        given(reportRepository.findById(2L)).willReturn(Optional.of(report));

        adminReportFacade.acceptReport(2L, false);

        assertThat(report.getStatus()).isEqualTo(ReportStatus.ACCEPTED);
        verify(boardCommentService, never()).deleteByAdmin(88L);
    }

    @Test
    @DisplayName("신고 승인+삭제 시 대상 게시글이 이미 삭제되어 있어도 예외 없이 ACCEPTED로 완료된다.")
    void acceptReport_targetAlreadyDeleted_stillAccepts() {
        Report report = Report.create(member(1L, "신고자"), ReportTargetType.BOARD, 55L, ReportReason.ABUSE, null);
        given(reportRepository.findById(1L)).willReturn(Optional.of(report));
        willThrow(new BoardException.BoardNotFoundException()).given(boardFacade).deleteBoardByAdmin(55L);

        adminReportFacade.acceptReport(1L, true);

        assertThat(report.getStatus()).isEqualTo(ReportStatus.ACCEPTED);
    }

    @Test
    @DisplayName("신고 기각 시 상태가 REJECTED로 변경되고 대상 콘텐츠는 삭제되지 않는다.")
    void rejectReport_transitionsToRejected() {
        Report report = Report.create(member(1L, "신고자"), ReportTargetType.VINTAGE_COMMENT, 77L, ReportReason.SPAM, null);
        given(reportRepository.findById(3L)).willReturn(Optional.of(report));

        adminReportFacade.rejectReport(3L);

        assertThat(report.getStatus()).isEqualTo(ReportStatus.REJECTED);
        verify(vintageCommentService, never()).deleteByAdmin(77L);
    }

    @Test
    @DisplayName("존재하지 않는 신고 ID를 승인하려 하면 EntityNotFoundException이 발생한다.")
    void acceptReport_notFound_throwsEntityNotFound() {
        given(reportRepository.findById(999L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> adminReportFacade.acceptReport(999L, false))
                .isInstanceOf(EntityNotFoundException.class);
    }

    @Test
    @DisplayName("신고 상세 조회 시 게시판 댓글 원문이 존재하면 게시글 링크와 댓글 내용을 반환한다.")
    void getReportDetail_boardCommentExists_returnsBoardLink() {
        ReportInfo.AdminSummary summary = new ReportInfo.AdminSummary(
                4L, 10L, "신고자", "r@test.com", ReportTargetType.BOARD_COMMENT, 30L,
                ReportReason.ABUSE, "비방 댓글", ReportStatus.PENDING,
                LocalDateTime.of(2026, 12, 25, 11, 0), LocalDateTime.of(2026, 12, 25, 11, 0));
        Board board = Board.create(member(20L, "작성자"), "글 제목", "글 본문");
        ReflectionTestUtils.setField(board, "boardId", 9L);
        BoardComment comment = BoardComment.createRoot(board, member(21L, "댓글러"), "비방 댓글 내용");
        ReflectionTestUtils.setField(comment, "boardCommentId", 30L);

        given(reportRepository.findAdminReportById(4L)).willReturn(Optional.of(summary));
        given(boardCommentService.findById(30L)).willReturn(Optional.of(comment));

        AdminReportFacade.AdminReportDetail detail = adminReportFacade.getReportDetail(4L);

        assertThat(detail.target().exists()).isTrue();
        assertThat(detail.target().adminLink()).isEqualTo("/admin/boards/9");
        assertThat(detail.target().content()).isEqualTo("비방 댓글 내용");
    }
}
