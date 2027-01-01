package com.vintly.infra.vintagerequest;

import com.querydsl.core.types.Projections;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.jpa.impl.JPAQuery;
import com.querydsl.jpa.impl.JPAQueryFactory;
import com.vintly.domain.vintagerequest.VintageRegisterRequestStatus;
import com.vintly.domain.vintagerequest.dto.VintageRegisterRequestInfo;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.support.PageableExecutionUtils;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Optional;

import static com.vintly.domain.member.entity.QMember.member;
import static com.vintly.domain.vintagerequest.entity.QVintageRegisterRequest.vintageRegisterRequest;

@Repository
@RequiredArgsConstructor
public class VintageRegisterRequestQueryDslRepository {

    private final JPAQueryFactory queryFactory;

    /**
     * 관리자용 매장 등록 요청 목록 조회.
     *
     * <p>신청자가 탈퇴하면 requester_id가 orphan 상태로 남으므로
     * leftJoin(vintageRegisterRequest.requester, member)으로 안전하게 조회한다.
     */
    public Page<VintageRegisterRequestInfo.AdminSummary> findAdminRequests(
            VintageRegisterRequestStatus status,
            String keyword,
            Pageable pageable
    ) {
        List<VintageRegisterRequestInfo.AdminSummary> content = queryFactory
                .select(Projections.constructor(
                        VintageRegisterRequestInfo.AdminSummary.class,
                        vintageRegisterRequest.requestId,
                        member.memberId,
                        member.nickname,
                        member.email,
                        vintageRegisterRequest.shopName,
                        vintageRegisterRequest.address,
                        vintageRegisterRequest.instagram,
                        vintageRegisterRequest.ownerName,
                        vintageRegisterRequest.contact,
                        vintageRegisterRequest.ownershipProofImgPath,
                        vintageRegisterRequest.privacyAgreed,
                        vintageRegisterRequest.privacyAgreedAt,
                        vintageRegisterRequest.status,
                        vintageRegisterRequest.adminMemo,
                        vintageRegisterRequest.createdAt,
                        vintageRegisterRequest.updatedAt
                ))
                .from(vintageRegisterRequest)
                .leftJoin(vintageRegisterRequest.requester, member)
                .where(eqStatus(status), containsKeyword(keyword))
                .orderBy(vintageRegisterRequest.requestId.desc())
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize())
                .fetch();

        JPAQuery<Long> countQuery = queryFactory
                .select(vintageRegisterRequest.count())
                .from(vintageRegisterRequest)
                .where(eqStatus(status), containsKeyword(keyword));

        return PageableExecutionUtils.getPage(content, pageable, countQuery::fetchOne);
    }

    public Optional<VintageRegisterRequestInfo.AdminSummary> findAdminRequestById(Long requestId) {
        VintageRegisterRequestInfo.AdminSummary result = queryFactory
                .select(Projections.constructor(
                        VintageRegisterRequestInfo.AdminSummary.class,
                        vintageRegisterRequest.requestId,
                        member.memberId,
                        member.nickname,
                        member.email,
                        vintageRegisterRequest.shopName,
                        vintageRegisterRequest.address,
                        vintageRegisterRequest.instagram,
                        vintageRegisterRequest.ownerName,
                        vintageRegisterRequest.contact,
                        vintageRegisterRequest.ownershipProofImgPath,
                        vintageRegisterRequest.privacyAgreed,
                        vintageRegisterRequest.privacyAgreedAt,
                        vintageRegisterRequest.status,
                        vintageRegisterRequest.adminMemo,
                        vintageRegisterRequest.createdAt,
                        vintageRegisterRequest.updatedAt
                ))
                .from(vintageRegisterRequest)
                .leftJoin(vintageRegisterRequest.requester, member)
                .where(vintageRegisterRequest.requestId.eq(requestId))
                .fetchOne();
        return Optional.ofNullable(result);
    }

    private BooleanExpression eqStatus(VintageRegisterRequestStatus status) {
        return status != null ? vintageRegisterRequest.status.eq(status) : null;
    }

    private BooleanExpression containsKeyword(String keyword) {
        if (!StringUtils.hasText(keyword)) {
            return null;
        }
        String trimmed = keyword.trim();
        return vintageRegisterRequest.shopName.containsIgnoreCase(trimmed)
                .or(vintageRegisterRequest.address.containsIgnoreCase(trimmed))
                .or(vintageRegisterRequest.ownerName.containsIgnoreCase(trimmed))
                .or(vintageRegisterRequest.contact.containsIgnoreCase(trimmed))
                .or(vintageRegisterRequest.instagram.containsIgnoreCase(trimmed));
    }
}
