package com.vintly.domain.follow.service;

import com.vintly.domain.block.service.MemberBlockService;
import com.vintly.domain.follow.dto.FollowInfo;
import com.vintly.domain.follow.entity.MemberFollow;
import com.vintly.domain.follow.repo.MemberFollowRepository;
import com.vintly.domain.member.Use;
import com.vintly.domain.member.entity.Member;
import com.vintly.domain.member.repo.MemberRepository;
import com.vintly.interfaces.member.MemberException;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class MemberFollowService {

    public static final int DEFAULT_FOLLOW_LIST_LIMIT = 100;
    public static final int DEFAULT_USER_SEARCH_LIMIT = 20;

    private final MemberFollowRepository followRepository;
    private final MemberRepository memberRepository;
    private final MemberBlockService memberBlockService;

    @Transactional(rollbackFor = Exception.class)
    public FollowInfo.FollowStatus follow(Long followerId, Long targetMemberId) {
        if (followerId.equals(targetMemberId)) {
            throw new IllegalArgumentException("자기 자신은 팔로우할 수 없습니다.");
        }
        Member follower = memberRepository.findById(followerId)
                .orElseThrow(MemberException.MemberNotFoundException::new);
        Member target = memberRepository.findById(targetMemberId)
                .filter(m -> m.getUseStatus() == Use.Y)
                .orElseThrow(MemberException.MemberNotFoundException::new);

        if (memberBlockService.isBlockedBy(followerId, targetMemberId)
                || memberBlockService.isBlockedBy(targetMemberId, followerId)) {
            throw new IllegalStateException("차단 관계인 회원은 팔로우할 수 없습니다.");
        }

        if (!followRepository.existsByFollowerIdAndFollowingId(followerId, targetMemberId)) {
            try {
                followRepository.save(MemberFollow.create(follower, target));
            } catch (DataIntegrityViolationException ignored) {
                // 동시 중복 팔로우 요청은 멱등 처리
            }
        }

        return new FollowInfo.FollowStatus(
                true,
                followRepository.countFollowers(targetMemberId),
                followRepository.countFollowing(targetMemberId)
        );
    }

    @Transactional(rollbackFor = Exception.class)
    public FollowInfo.FollowStatus unfollow(Long followerId, Long targetMemberId) {
        if (!followerId.equals(targetMemberId)) {
            followRepository.deleteByFollowerIdAndFollowingId(followerId, targetMemberId);
        }
        return new FollowInfo.FollowStatus(
                false,
                followRepository.countFollowers(targetMemberId),
                followRepository.countFollowing(targetMemberId)
        );
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteBetween(Long memberAId, Long memberBId) {
        followRepository.deleteBetween(memberAId, memberBId);
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteAllByMemberId(Long memberId) {
        followRepository.deleteAllByMemberId(memberId);
    }

    @Transactional(readOnly = true)
    public long countFollowers(Long memberId) {
        return followRepository.countFollowers(memberId);
    }

    @Transactional(readOnly = true)
    public long countFollowing(Long memberId) {
        return followRepository.countFollowing(memberId);
    }

    @Transactional(readOnly = true)
    public boolean isFollowing(Long followerId, Long targetMemberId) {
        if (followerId == null || targetMemberId == null || followerId.equals(targetMemberId)) {
            return false;
        }
        return followRepository.existsByFollowerIdAndFollowingId(followerId, targetMemberId);
    }

    @Transactional(readOnly = true)
    public List<Long> findFollowingIds(Long followerId) {
        if (followerId == null) return List.of();
        return followRepository.findFollowingIds(followerId);
    }

    @Transactional(readOnly = true)
    public Set<Long> findFollowingIdsIn(Long followerId, Collection<Long> targetIds) {
        return followRepository.findFollowingIdsIn(followerId, targetIds);
    }

    @Transactional(readOnly = true)
    public List<FollowInfo.UserSummary> findFollowers(Long targetMemberId, Long viewerMemberId) {
        List<Long> blockedIds = viewerMemberId != null ? memberBlockService.findBlockedIds(viewerMemberId) : List.of();
        List<Member> members = followRepository.findFollowerMembers(targetMemberId, blockedIds, DEFAULT_FOLLOW_LIST_LIMIT);
        return toUserSummaries(members, viewerMemberId);
    }

    @Transactional(readOnly = true)
    public List<FollowInfo.UserSummary> findFollowing(Long targetMemberId, Long viewerMemberId) {
        List<Long> blockedIds = viewerMemberId != null ? memberBlockService.findBlockedIds(viewerMemberId) : List.of();
        List<Member> members = followRepository.findFollowingMembers(targetMemberId, blockedIds, DEFAULT_FOLLOW_LIST_LIMIT);
        return toUserSummaries(members, viewerMemberId);
    }

    @Transactional(readOnly = true)
    public List<FollowInfo.UserSummary> searchUsers(String keyword, Long viewerMemberId) {
        List<Long> blockedIds = viewerMemberId != null ? memberBlockService.findBlockedIds(viewerMemberId) : List.of();
        List<Member> members = followRepository.searchActiveMembersByNickname(keyword, blockedIds, DEFAULT_USER_SEARCH_LIMIT);
        return toUserSummaries(members, viewerMemberId);
    }

    private List<FollowInfo.UserSummary> toUserSummaries(List<Member> members, Long viewerMemberId) {
        if (members.isEmpty()) return List.of();
        List<Long> ids = members.stream().map(Member::getMemberId).toList();
        Set<Long> followingSet = viewerMemberId != null
                ? followRepository.findFollowingIdsIn(viewerMemberId, ids)
                : Set.of();

        return members.stream()
                .map(m -> new FollowInfo.UserSummary(
                        m.getMemberId(),
                        m.getNickname(),
                        m.getProfileImgPath(),
                        m.getBio(),
                        followingSet.contains(m.getMemberId())
                ))
                .toList();
    }
}
