package com.vintly.infra.member;

import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.jpa.impl.JPAQuery;
import com.querydsl.jpa.impl.JPAQueryFactory;
import com.vintly.domain.member.Use;
import com.vintly.domain.member.entity.Member;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.support.PageableExecutionUtils;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;

import java.util.List;

import static com.vintly.domain.member.entity.QMember.member;

@Repository
@RequiredArgsConstructor
public class MemberQueryDslRepository {

    private final JPAQueryFactory queryFactory;

    public Page<Member> findAdminMembers(String keyword, Use status, Pageable pageable) {
        List<Member> content = queryFactory
                .selectFrom(member)
                .where(containsKeyword(keyword), eqStatus(status))
                .orderBy(member.memberId.desc())
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize())
                .fetch();

        JPAQuery<Long> countQuery = queryFactory
                .select(member.count())
                .from(member)
                .where(containsKeyword(keyword), eqStatus(status));

        return PageableExecutionUtils.getPage(content, pageable, countQuery::fetchOne);
    }

    private BooleanExpression containsKeyword(String keyword) {
        if (!StringUtils.hasText(keyword)) return null;
        String trimmed = keyword.trim();
        return member.email.containsIgnoreCase(trimmed)
                .or(member.nickname.containsIgnoreCase(trimmed));
    }

    private BooleanExpression eqStatus(Use status) {
        return status != null ? member.useStatus.eq(status) : null;
    }
}
