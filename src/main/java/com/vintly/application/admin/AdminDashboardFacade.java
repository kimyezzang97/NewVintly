package com.vintly.application.admin;

import com.vintly.domain.board.repo.BoardRepository;
import com.vintly.domain.member.repo.MemberRepository;
import com.vintly.domain.report.ReportStatus;
import com.vintly.domain.report.dto.ReportInfo;
import com.vintly.domain.report.repo.ReportRepository;
import com.vintly.domain.vintage.repo.VintageRepository;
import com.vintly.domain.vintagerequest.VintageRegisterRequestStatus;
import com.vintly.domain.vintagerequest.repo.VintageRegisterRequestRepository;
import com.vintly.domain.youtube.repo.YoutubeLinkRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Component
@RequiredArgsConstructor
public class AdminDashboardFacade {

    private static final int RECENT_PENDING_LIMIT = 5;

    private final VintageRepository vintageRepository;
    private final VintageRegisterRequestRepository vintageRegisterRequestRepository;
    private final ReportRepository reportRepository;
    private final MemberRepository memberRepository;
    private final BoardRepository boardRepository;
    private final YoutubeLinkRepository youtubeLinkRepository;

    @Transactional(readOnly = true)
    public DashboardStats getDashboardStats() {
        long vintageCount = vintageRepository.count();
        long pendingShopRequestCount = vintageRegisterRequestRepository
                .countByStatus(VintageRegisterRequestStatus.PENDING);
        long pendingReportCount = reportRepository.countByStatus(ReportStatus.PENDING);
        long memberCount = memberRepository.countAll();
        long boardCount = boardRepository.count();
        long youtubeCount = youtubeLinkRepository.count();
        List<ReportInfo.AdminSummary> recentPendingReports = reportRepository
                .findAdminReports(ReportStatus.PENDING, null, PageRequest.of(0, RECENT_PENDING_LIMIT))
                .getContent();

        return new DashboardStats(
                vintageCount,
                pendingReportCount,
                memberCount,
                boardCount,
                youtubeCount,
                pendingShopRequestCount,
                recentPendingReports
        );
    }

    public record DashboardStats(
            long vintageCount,
            long pendingReportCount,
            long memberCount,
            long boardCount,
            long youtubeCount,
            long pendingShopRequestCount,
            List<ReportInfo.AdminSummary> recentPendingReports
    ) {
        public DashboardStats(
                long vintageCount,
                long pendingReportCount,
                long memberCount,
                long boardCount,
                long youtubeCount,
                List<ReportInfo.AdminSummary> recentPendingReports
        ) {
            this(vintageCount, pendingReportCount, memberCount, boardCount, youtubeCount, 0L, recentPendingReports);
        }
    }
}
