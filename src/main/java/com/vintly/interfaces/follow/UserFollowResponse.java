package com.vintly.interfaces.follow;

import com.vintly.domain.follow.dto.FollowInfo;

public class UserFollowResponse {

    public record UserSummary(
            Long memberId,
            String nickname,
            String profileImgPath,
            String bio,
            boolean following
    ) {
        public static UserSummary from(FollowInfo.UserSummary info) {
            return new UserSummary(
                    info.memberId(),
                    info.nickname(),
                    info.profileImgPath(),
                    info.bio(),
                    info.following()
            );
        }
    }

    public record FollowStatus(
            boolean following,
            long followerCount,
            long followingCount
    ) {
        public static FollowStatus from(FollowInfo.FollowStatus info) {
            return new FollowStatus(info.following(), info.followerCount(), info.followingCount());
        }
    }

    public record UserProfile(
            Long memberId,
            String nickname,
            String profileImgPath,
            String bio,
            long feedCount,
            long followerCount,
            long followingCount,
            boolean following,
            boolean followedBy,
            boolean me,
            boolean blocked
    ) {
        public static UserProfile from(FollowInfo.UserProfile info) {
            return new UserProfile(
                    info.memberId(),
                    info.nickname(),
                    info.profileImgPath(),
                    info.bio(),
                    info.feedCount(),
                    info.followerCount(),
                    info.followingCount(),
                    info.following(),
                    info.followedBy(),
                    info.me(),
                    info.blocked()
            );
        }
    }
}
