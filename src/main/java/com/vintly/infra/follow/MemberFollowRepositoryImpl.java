package com.vintly.infra.follow;

import com.vintly.domain.follow.entity.MemberFollow;
import com.vintly.domain.follow.repo.MemberFollowRepository;
import com.vintly.domain.member.entity.Member;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Repository
@RequiredArgsConstructor
public class MemberFollowRepositoryImpl implements MemberFollowRepository {

    private final MemberFollowJpaRepository jpaRepository;
    private final MemberFollowQueryDslRepository queryDslRepository;

    @Override
    public MemberFollow save(MemberFollow follow) {
        return jpaRepository.save(follow);
    }

    @Override
    public boolean existsByFollowerIdAndFollowingId(Long followerId, Long followingId) {
        return jpaRepository.existsByFollower_MemberIdAndFollowing_MemberId(followerId, followingId);
    }

    @Override
    public void deleteByFollowerIdAndFollowingId(Long followerId, Long followingId) {
        jpaRepository.deleteByFollowerIdAndFollowingId(followerId, followingId);
    }

    @Override
    public void deleteBetween(Long memberAId, Long memberBId) {
        jpaRepository.deleteBetween(memberAId, memberBId);
    }

    @Override
    public void deleteAllByMemberId(Long memberId) {
        jpaRepository.deleteAllByMemberId(memberId);
    }

    @Override
    public long countFollowers(Long memberId) {
        return jpaRepository.countByFollowing_MemberId(memberId);
    }

    @Override
    public long countFollowing(Long memberId) {
        return jpaRepository.countByFollower_MemberId(memberId);
    }

    @Override
    public List<Long> findFollowingIds(Long followerId) {
        return jpaRepository.findFollowingIdsByFollowerId(followerId);
    }

    @Override
    public Set<Long> findFollowingIdsIn(Long followerId, Collection<Long> targetIds) {
        if (followerId == null || targetIds == null || targetIds.isEmpty()) {
            return Set.of();
        }
        return new HashSet<>(jpaRepository.findFollowingIdsByFollowerIdAndTargetIds(followerId, targetIds));
    }

    @Override
    public List<Member> findFollowerMembers(Long memberId, List<Long> excludeMemberIds, int limit) {
        return queryDslRepository.findFollowerMembers(memberId, excludeMemberIds, limit);
    }

    @Override
    public List<Member> findFollowingMembers(Long memberId, List<Long> excludeMemberIds, int limit) {
        return queryDslRepository.findFollowingMembers(memberId, excludeMemberIds, limit);
    }

    @Override
    public List<Member> searchActiveMembersByNickname(String keyword, List<Long> excludeMemberIds, int limit) {
        return queryDslRepository.searchActiveMembersByNickname(keyword, excludeMemberIds, limit);
    }
}
