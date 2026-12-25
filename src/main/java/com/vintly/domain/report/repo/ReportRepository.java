package com.vintly.domain.report.repo;

import com.vintly.domain.report.ReportStatus;
import com.vintly.domain.report.ReportTargetType;
import com.vintly.domain.report.dto.ReportInfo;
import com.vintly.domain.report.entity.Report;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;

public interface ReportRepository {

    // 신고 접수 저장. 중복이면 DataIntegrityViolationException 이 즉시 발생한다 (구현체 주석 참고)
    Report save(Report report);

    // 중복 신고 사전 확인 (신고자 + 대상 종류 + 대상 ID 조합)
    boolean existsByReporterIdAndTarget(Long reporterId, ReportTargetType targetType, Long targetId);

    // 내 신고 내역 (최신순)
    List<Report> findAllByReporterId(Long reporterId);

    Optional<Report> findById(Long reportId);

    // 관리자용 신고 목록 (상태/대상 필터 + 최신순 페이징, 탈퇴 신고자 leftJoin 안전 처리)
    Page<ReportInfo.AdminSummary> findAdminReports(ReportStatus status, ReportTargetType targetType, Pageable pageable);

    // 관리자용 신고 단건 요약 조회
    Optional<ReportInfo.AdminSummary> findAdminReportById(Long reportId);

    long countByStatus(ReportStatus status);

    long countAll();
}
