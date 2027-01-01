package com.vintly.infra.config.swagger.api;

import com.vintly.interfaces.feed.FeedRequest;
import com.vintly.interfaces.feed.FeedResponse;
import com.vintly.interfaces.presentation.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

@Tag(name = "Feed", description = "SNS 피드 API")
public interface SwaggerFeedApi {

    @Operation(summary = "전체 피드 목록 조회", description = "최신 피드를 커서 페이징으로 조회합니다. 장르/매장 필터를 지원합니다.")
    ApiResponse<FeedResponse.Slice> getExploreFeeds(
            @RequestParam(required = false) Long lastId,
            @RequestParam(defaultValue = "12") int size,
            @RequestParam(required = false) Long genreId,
            @RequestParam(required = false) Long vintageId
    );

    @Operation(summary = "팔로잉 피드 목록 조회", description = "팔로우한 회원 및 본인의 피드를 최신순으로 조회합니다.", security = @SecurityRequirement(name = "access"))
    ApiResponse<FeedResponse.Slice> getFollowingFeeds(
            @RequestParam(required = false) Long lastId,
            @RequestParam(defaultValue = "12") int size
    );

    @Operation(summary = "피드 상세 조회", description = "피드 상세 정보와 댓글 목록을 조회합니다.")
    ApiResponse<FeedResponse.Detail> getFeedDetail(@PathVariable Long feedId);

    @Operation(summary = "피드 작성", description = "사진(1~5장), 내용, 선택 방문 매장 및 장르(최대 3개)로 피드를 작성합니다.", security = @SecurityRequirement(name = "access"))
    ApiResponse<FeedResponse.Create> createFeed(@Valid @ModelAttribute FeedRequest.Create req);

    @Operation(summary = "피드 수정", description = "작성자 본인이 피드를 수정합니다.", security = @SecurityRequirement(name = "access"))
    ApiResponse<Void> updateFeed(@PathVariable Long feedId, @Valid @ModelAttribute FeedRequest.Update req);

    @Operation(summary = "피드 삭제", description = "작성자 본인이 피드를 삭제합니다.", security = @SecurityRequirement(name = "access"))
    ApiResponse<Void> deleteFeed(@PathVariable Long feedId);

    @Operation(summary = "피드 좋아요", description = "피드에 좋아요를 추가합니다 (멱등).", security = @SecurityRequirement(name = "access"))
    ApiResponse<FeedResponse.LikeStatus> likeFeed(@PathVariable Long feedId);

    @Operation(summary = "피드 좋아요 취소", description = "피드 좋아요를 취소합니다 (멱등).", security = @SecurityRequirement(name = "access"))
    ApiResponse<FeedResponse.LikeStatus> unlikeFeed(@PathVariable Long feedId);

    @Operation(summary = "피드 댓글 작성", description = "피드에 댓글 또는 대댓글을 작성합니다.", security = @SecurityRequirement(name = "access"))
    ApiResponse<FeedResponse.CommentCreate> createComment(
            @PathVariable Long feedId,
            @Valid @RequestBody FeedRequest.CreateComment req
    );

    @Operation(summary = "피드 댓글 수정", description = "작성자 본인이 댓글을 수정합니다.", security = @SecurityRequirement(name = "access"))
    ApiResponse<Void> updateComment(
            @PathVariable Long feedId,
            @PathVariable Long commentId,
            @Valid @RequestBody FeedRequest.UpdateComment req
    );

    @Operation(summary = "피드 댓글 삭제", description = "작성자 본인이 댓글을 삭제합니다.", security = @SecurityRequirement(name = "access"))
    ApiResponse<Void> deleteComment(@PathVariable Long feedId, @PathVariable Long commentId);
}
