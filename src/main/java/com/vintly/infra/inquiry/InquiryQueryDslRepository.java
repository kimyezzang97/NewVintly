package com.vintly.infra.inquiry;

import com.querydsl.core.types.Projections;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.jpa.impl.JPAQuery;
import com.querydsl.jpa.impl.JPAQueryFactory;
import com.vintly.domain.inquiry.InquiryCategory;
import com.vintly.domain.inquiry.InquiryStatus;
import com.vintly.domain.inquiry.dto.InquiryInfo;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.support.PageableExecutionUtils;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Optional;

import static com.vintly.domain.inquiry.entity.QInquiry.inquiry;
import static com.vintly.domain.member.entity.QMember.member;

@Repository
@RequiredArgsConstructor
public class InquiryQueryDslRepository {

    private final JPAQueryFactory queryFactory;

    /**
     * 관리자용 문의 목록 조회.
     * 작성 회원이 탈퇴해도 문의 이력을 보존하므로 leftJoin으로 안전하게 조회한다.
     */
    public Page<InquiryInfo.AdminSummary> findAdminInquiries(
            InquiryStatus status,
            InquiryCategory category,
            String keyword,
            Pageable pageable
    ) {
        List<InquiryInfo.AdminSummary> content = queryFactory
                .select(Projections.constructor(
                        InquiryInfo.AdminSummary.class,
                        inquiry.inquiryId,
                        member.memberId,
                        member.nickname,
                        member.email,
                        inquiry.category,
                        inquiry.title,
                        inquiry.content,
                        inquiry.status,
                        inquiry.adminReply,
                        inquiry.answeredAt,
                        inquiry.createdAt,
                        inquiry.updatedAt
                ))
                .from(inquiry)
                .leftJoin(inquiry.member, member)
                .where(eqStatus(status), eqCategory(category), containsKeyword(keyword))
                .orderBy(inquiry.inquiryId.desc())
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize())
                .fetch();

        JPAQuery<Long> countQuery = queryFactory
                .select(inquiry.count())
                .from(inquiry)
                .leftJoin(inquiry.member, member)
                .where(eqStatus(status), eqCategory(category), containsKeyword(keyword));

        return PageableExecutionUtils.getPage(content, pageable, countQuery::fetchOne);
    }

    public Optional<InquiryInfo.AdminSummary> findAdminInquiryById(Long inquiryId) {
        InquiryInfo.AdminSummary result = queryFactory
                .select(Projections.constructor(
                        InquiryInfo.AdminSummary.class,
                        inquiry.inquiryId,
                        member.memberId,
                        member.nickname,
                        member.email,
                        inquiry.category,
                        inquiry.title,
                        inquiry.content,
                        inquiry.status,
                        inquiry.adminReply,
                        inquiry.answeredAt,
                        inquiry.createdAt,
                        inquiry.updatedAt
                ))
                .from(inquiry)
                .leftJoin(inquiry.member, member)
                .where(inquiry.inquiryId.eq(inquiryId))
                .fetchOne();
        return Optional.ofNullable(result);
    }

    private BooleanExpression eqStatus(InquiryStatus status) {
        return status != null ? inquiry.status.eq(status) : null;
    }

    private BooleanExpression eqCategory(InquiryCategory category) {
        return category != null ? inquiry.category.eq(category) : null;
    }

    private BooleanExpression containsKeyword(String keyword) {
        if (!StringUtils.hasText(keyword)) {
            return null;
        }
        String trimmed = keyword.trim();
        return inquiry.title.containsIgnoreCase(trimmed)
                .or(inquiry.content.containsIgnoreCase(trimmed))
                .or(member.nickname.containsIgnoreCase(trimmed))
                .or(member.email.containsIgnoreCase(trimmed));
    }
}
