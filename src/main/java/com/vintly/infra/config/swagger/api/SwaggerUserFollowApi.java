package com.vintly.infra.config.swagger.api;

import com.vintly.interfaces.feed.FeedResponse;
import com.vintly.interfaces.follow.UserFollowResponse;
import com.vintly.interfaces.presentation.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

@Tag(name = "UserFollow", description = "유저 프로필 · 팔로우 · 닉네임 검색 API")
public interface SwaggerUserFollowApi {

    @Operation(summary = "닉네임으로 유저 검색", description = "닉네임 키워드로 정상 회원을 검색합니다. 비로그인도 조회 가능합니다.")
    ApiResponse<List<UserFollowResponse.UserSummary>> searchUsers(
            @RequestParam(required = false, defaultValue = "") String keyword
    );

    @Operation(summary = "유저 프로필 조회", description = "특정 회원의 프로필, 피드 수, 팔로워/팔로잉 수 및 팔로우 상태를 조회합니다.")
    ApiResponse<UserFollowResponse.UserProfile> getUserProfile(@PathVariable Long memberId);

    @Operation(summary = "유저 피드 목록 조회", description = "특정 회원이 작성한 피드를 최신순으로 커서 페이징 조회합니다.")
    ApiResponse<FeedResponse.Slice> getUserFeeds(
            @PathVariable Long memberId,
            @RequestParam(required = false) Long lastId,
            @RequestParam(defaultValue = "18") int size
    );

    @Operation(summary = "팔로워 목록 조회", description = "특정 회원을 팔로우하는 회원 목록을 조회합니다.")
    ApiResponse<List<UserFollowResponse.UserSummary>> getFollowers(@PathVariable Long memberId);

    @Operation(summary = "팔로잉 목록 조회", description = "특정 회원이 팔로우 중인 회원 목록을 조회합니다.")
    ApiResponse<List<UserFollowResponse.UserSummary>> getFollowing(@PathVariable Long memberId);

    @Operation(summary = "유저 팔로우", description = "대상 회원을 팔로우합니다 (멱등).", security = @SecurityRequirement(name = "access"))
    ApiResponse<UserFollowResponse.FollowStatus> follow(@PathVariable Long memberId);

    @Operation(summary = "유저 언팔로우", description = "대상 회원의 팔로우를 해제합니다 (멱등).", security = @SecurityRequirement(name = "access"))
    ApiResponse<UserFollowResponse.FollowStatus> unfollow(@PathVariable Long memberId);
}
