package com.vintly.infra.follow;

import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.jpa.impl.JPAQueryFactory;
import com.vintly.domain.member.Use;
import com.vintly.domain.member.entity.Member;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;

import java.util.List;

import static com.vintly.domain.follow.entity.QMemberFollow.memberFollow;
import static com.vintly.domain.member.entity.QMember.member;

@Repository
@RequiredArgsConstructor
public class MemberFollowQueryDslRepository {

    private final JPAQueryFactory queryFactory;

    public List<Member> findFollowerMembers(Long targetMemberId, List<Long> excludeIds, int limit) {
        return queryFactory
                .select(member)
                .from(memberFollow)
                .join(memberFollow.follower, member)
                .where(
                        memberFollow.following.memberId.eq(targetMemberId),
                        member.useStatus.eq(Use.Y),
                        notInExcluded(excludeIds)
                )
                .orderBy(memberFollow.followId.desc())
                .limit(limit)
                .fetch();
    }

    public List<Member> findFollowingMembers(Long targetMemberId, List<Long> excludeIds, int limit) {
        return queryFactory
                .select(member)
                .from(memberFollow)
                .join(memberFollow.following, member)
                .where(
                        memberFollow.follower.memberId.eq(targetMemberId),
                        member.useStatus.eq(Use.Y),
                        notInExcluded(excludeIds)
                )
                .orderBy(memberFollow.followId.desc())
                .limit(limit)
                .fetch();
    }

    public List<Member> searchActiveMembersByNickname(String keyword, List<Long> excludeIds, int limit) {
        if (!StringUtils.hasText(keyword)) {
            return List.of();
        }
        String trimmed = keyword.trim();
        return queryFactory
                .selectFrom(member)
                .where(
                        member.useStatus.eq(Use.Y),
                        member.nickname.containsIgnoreCase(trimmed),
                        notInExcluded(excludeIds)
                )
                .orderBy(member.nickname.asc(), member.memberId.asc())
                .limit(limit)
                .fetch();
    }

    private BooleanExpression notInExcluded(List<Long> excludeIds) {
        return (excludeIds != null && !excludeIds.isEmpty())
                ? member.memberId.notIn(excludeIds)
                : null;
    }
}
