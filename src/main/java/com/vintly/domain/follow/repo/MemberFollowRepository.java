package com.vintly.domain.follow.repo;

import com.vintly.domain.follow.entity.MemberFollow;
import com.vintly.domain.member.entity.Member;

import java.util.Collection;
import java.util.List;
import java.util.Set;

public interface MemberFollowRepository {

    MemberFollow save(MemberFollow follow);

    boolean existsByFollowerIdAndFollowingId(Long followerId, Long followingId);

    void deleteByFollowerIdAndFollowingId(Long followerId, Long followingId);

    void deleteBetween(Long memberAId, Long memberBId);

    void deleteAllByMemberId(Long memberId);

    long countFollowers(Long memberId);

    long countFollowing(Long memberId);

    List<Long> findFollowingIds(Long followerId);

    Set<Long> findFollowingIdsIn(Long followerId, Collection<Long> targetIds);

    List<Member> findFollowerMembers(Long memberId, List<Long> excludeMemberIds, int limit);

    List<Member> findFollowingMembers(Long memberId, List<Long> excludeMemberIds, int limit);

    List<Member> searchActiveMembersByNickname(String keyword, List<Long> excludeMemberIds, int limit);
}
