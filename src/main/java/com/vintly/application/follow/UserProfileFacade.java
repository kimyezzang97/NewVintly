package com.vintly.application.follow;

import com.vintly.domain.block.service.MemberBlockService;
import com.vintly.domain.feed.repo.FeedRepository;
import com.vintly.domain.follow.dto.FollowInfo;
import com.vintly.domain.follow.service.MemberFollowService;
import com.vintly.domain.member.Use;
import com.vintly.domain.member.entity.Member;
import com.vintly.domain.member.repo.MemberRepository;
import com.vintly.interfaces.member.MemberException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class UserProfileFacade {

    private final MemberRepository memberRepository;
    private final FeedRepository feedRepository;
    private final MemberFollowService memberFollowService;
    private final MemberBlockService memberBlockService;

    @Transactional(readOnly = true)
    public FollowInfo.UserProfile getUserProfile(Long targetMemberId, Long viewerId) {
        Member target = memberRepository.findById(targetMemberId)
                .filter(m -> m.getUseStatus() == Use.Y)
                .orElseThrow(MemberException.MemberNotFoundException::new);

        boolean me = viewerId != null && viewerId.equals(targetMemberId);
        boolean blocked = false;
        if (viewerId != null && !me) {
            blocked = memberBlockService.findBlockedIds(viewerId).contains(targetMemberId);
        }

        long feedCount = feedRepository.countByMemberId(targetMemberId);
        long followerCount = memberFollowService.countFollowers(targetMemberId);
        long followingCount = memberFollowService.countFollowing(targetMemberId);
        boolean following = !me && !blocked && memberFollowService.isFollowing(viewerId, targetMemberId);
        boolean followedBy = !me && !blocked && memberFollowService.isFollowing(targetMemberId, viewerId);

        return new FollowInfo.UserProfile(
                target.getMemberId(),
                target.getNickname(),
                target.getProfileImgPath(),
                target.getBio(),
                feedCount,
                followerCount,
                followingCount,
                following,
                followedBy,
                me,
                blocked
        );
    }
}
