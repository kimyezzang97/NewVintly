package com.vintly.infra.report;

import com.querydsl.core.types.Projections;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.jpa.impl.JPAQuery;
import com.querydsl.jpa.impl.JPAQueryFactory;
import com.vintly.domain.report.ReportStatus;
import com.vintly.domain.report.ReportTargetType;
import com.vintly.domain.report.dto.ReportInfo;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.support.PageableExecutionUtils;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

import static com.vintly.domain.member.entity.QMember.member;
import static com.vintly.domain.report.entity.QReport.report;

@Repository
@RequiredArgsConstructor
public class ReportQueryDslRepository {

    private final JPAQueryFactory queryFactory;

    /**
     * 관리자용 신고 목록 조회.
     *
     * <p>신고자가 탈퇴하면 report.reporter_id가 orphan 상태로 남으므로
     * leftJoin(report.reporter, member)으로 안전하게 조회한다.
     */
    public Page<ReportInfo.AdminSummary> findAdminReports(
            ReportStatus status,
            ReportTargetType targetType,
            Pageable pageable
    ) {
        List<ReportInfo.AdminSummary> content = queryFactory
                .select(Projections.constructor(
                        ReportInfo.AdminSummary.class,
                        report.reportId,
                        member.memberId,
                        member.nickname,
                        member.email,
                        report.targetType,
                        report.targetId,
                        report.reason,
                        report.detail,
                        report.status,
                        report.createdAt,
                        report.updatedAt
                ))
                .from(report)
                .leftJoin(report.reporter, member)
                .where(eqStatus(status), eqTargetType(targetType))
                .orderBy(report.reportId.desc())
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize())
                .fetch();

        JPAQuery<Long> countQuery = queryFactory
                .select(report.count())
                .from(report)
                .where(eqStatus(status), eqTargetType(targetType));

        return PageableExecutionUtils.getPage(content, pageable, countQuery::fetchOne);
    }

    public Optional<ReportInfo.AdminSummary> findAdminReportById(Long reportId) {
        ReportInfo.AdminSummary result = queryFactory
                .select(Projections.constructor(
                        ReportInfo.AdminSummary.class,
                        report.reportId,
                        member.memberId,
                        member.nickname,
                        member.email,
                        report.targetType,
                        report.targetId,
                        report.reason,
                        report.detail,
                        report.status,
                        report.createdAt,
                        report.updatedAt
                ))
                .from(report)
                .leftJoin(report.reporter, member)
                .where(report.reportId.eq(reportId))
                .fetchOne();
        return Optional.ofNullable(result);
    }

    private BooleanExpression eqStatus(ReportStatus status) {
        return status != null ? report.status.eq(status) : null;
    }

    private BooleanExpression eqTargetType(ReportTargetType targetType) {
        return targetType != null ? report.targetType.eq(targetType) : null;
    }
}
