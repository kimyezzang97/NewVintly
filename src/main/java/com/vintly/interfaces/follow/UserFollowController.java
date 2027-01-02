package com.vintly.interfaces.follow;

import com.vintly.application.feed.FeedFacade;
import com.vintly.application.follow.UserProfileFacade;
import com.vintly.domain.follow.service.MemberFollowService;
import com.vintly.infra.config.swagger.api.SwaggerUserFollowApi;
import com.vintly.infra.util.SecurityUtil;
import com.vintly.interfaces.feed.FeedResponse;
import com.vintly.interfaces.presentation.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
public class UserFollowController implements SwaggerUserFollowApi {

    private final MemberFollowService memberFollowService;
    private final UserProfileFacade userProfileFacade;
    private final FeedFacade feedFacade;

    @GetMapping("/search")
    public ApiResponse<List<UserFollowResponse.UserSummary>> searchUsers(
            @RequestParam(required = false, defaultValue = "") String keyword
    ) {
        Long viewerId = SecurityUtil.findCurrentMemberId().orElse(null);
        List<UserFollowResponse.UserSummary> items = memberFollowService.searchUsers(keyword, viewerId)
                .stream()
                .map(UserFollowResponse.UserSummary::from)
                .toList();
        return new ApiResponse<>(true, 200, "", items);
    }

    @GetMapping("/{memberId}")
    public ApiResponse<UserFollowResponse.UserProfile> getUserProfile(@PathVariable Long memberId) {
        Long viewerId = SecurityUtil.findCurrentMemberId().orElse(null);
        return new ApiResponse<>(
                true,
                200,
                "",
                UserFollowResponse.UserProfile.from(userProfileFacade.getUserProfile(memberId, viewerId))
        );
    }

    @GetMapping("/{memberId}/feeds")
    public ApiResponse<FeedResponse.Slice> getUserFeeds(
            @PathVariable Long memberId,
            @RequestParam(required = false) Long lastId,
            @RequestParam(defaultValue = "18") int size
    ) {
        Long viewerId = SecurityUtil.findCurrentMemberId().orElse(null);
        return new ApiResponse<>(
                true,
                200,
                "",
                FeedResponse.Slice.from(feedFacade.getUserFeeds(memberId, lastId, size, viewerId))
        );
    }

    @GetMapping("/{memberId}/followers")
    public ApiResponse<List<UserFollowResponse.UserSummary>> getFollowers(@PathVariable Long memberId) {
        Long viewerId = SecurityUtil.findCurrentMemberId().orElse(null);
        List<UserFollowResponse.UserSummary> items = memberFollowService.findFollowers(memberId, viewerId)
                .stream()
                .map(UserFollowResponse.UserSummary::from)
                .toList();
        return new ApiResponse<>(true, 200, "", items);
    }

    @GetMapping("/{memberId}/following")
    public ApiResponse<List<UserFollowResponse.UserSummary>> getFollowing(@PathVariable Long memberId) {
        Long viewerId = SecurityUtil.findCurrentMemberId().orElse(null);
        List<UserFollowResponse.UserSummary> items = memberFollowService.findFollowing(memberId, viewerId)
                .stream()
                .map(UserFollowResponse.UserSummary::from)
                .toList();
        return new ApiResponse<>(true, 200, "", items);
    }

    @PostMapping("/{memberId}/follow")
    public ApiResponse<UserFollowResponse.FollowStatus> follow(@PathVariable Long memberId) {
        Long viewerId = SecurityUtil.getCurrentMemberId();
        return new ApiResponse<>(
                true,
                200,
                "팔로우했습니다.",
                UserFollowResponse.FollowStatus.from(memberFollowService.follow(viewerId, memberId))
        );
    }

    @DeleteMapping("/{memberId}/follow")
    public ApiResponse<UserFollowResponse.FollowStatus> unfollow(@PathVariable Long memberId) {
        Long viewerId = SecurityUtil.getCurrentMemberId();
        return new ApiResponse<>(
                true,
                200,
                "팔로우를 취소했습니다.",
                UserFollowResponse.FollowStatus.from(memberFollowService.unfollow(viewerId, memberId))
        );
    }
}
