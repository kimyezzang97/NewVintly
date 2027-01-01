package com.vintly.domain.follow.dto;

public class FollowInfo {

    public record UserSummary(
            Long memberId,
            String nickname,
            String profileImgPath,
            String bio,
            boolean following
    ) {}

    public record FollowStatus(
            boolean following,
            long followerCount,
            long followingCount
    ) {}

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
    ) {}
}
