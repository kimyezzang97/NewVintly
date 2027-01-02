package com.vintly.interfaces.feed;

import com.vintly.application.feed.FeedFacade;
import com.vintly.domain.feed.entity.FeedComment;
import com.vintly.infra.config.swagger.api.SwaggerFeedApi;
import com.vintly.infra.util.SecurityUtil;
import com.vintly.interfaces.presentation.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/feeds")
@RequiredArgsConstructor
@Validated
public class FeedController implements SwaggerFeedApi {

    private final FeedFacade feedFacade;

    @GetMapping
    public ApiResponse<FeedResponse.Slice> getExploreFeeds(
            @RequestParam(required = false) Long lastId,
            @RequestParam(defaultValue = "12") int size,
            @RequestParam(required = false) Long genreId,
            @RequestParam(required = false) Long vintageId
    ) {
        Long viewerId = SecurityUtil.findCurrentMemberId().orElse(null);
        return new ApiResponse<>(
                true,
                200,
                "",
                FeedResponse.Slice.from(feedFacade.getExploreFeeds(lastId, size, genreId, vintageId, viewerId))
        );
    }

    @GetMapping("/following")
    public ApiResponse<FeedResponse.Slice> getFollowingFeeds(
            @RequestParam(required = false) Long lastId,
            @RequestParam(defaultValue = "12") int size
    ) {
        Long viewerId = SecurityUtil.getCurrentMemberId();
        return new ApiResponse<>(
                true,
                200,
                "",
                FeedResponse.Slice.from(feedFacade.getFollowingFeeds(lastId, size, viewerId))
        );
    }

    @GetMapping("/{feedId}")
    public ApiResponse<FeedResponse.Detail> getFeedDetail(@PathVariable Long feedId) {
        Long viewerId = SecurityUtil.findCurrentMemberId().orElse(null);
        return new ApiResponse<>(
                true,
                200,
                "",
                FeedResponse.Detail.from(feedFacade.getFeedDetail(feedId, viewerId))
        );
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<FeedResponse.Create> createFeed(@Valid @ModelAttribute FeedRequest.Create req) {
        Long feedId = feedFacade.createFeed(
                SecurityUtil.getCurrentMemberId(),
                req.content(),
                req.images(),
                req.vintageId(),
                req.genreIds()
        );
        return new ApiResponse<>(true, 200, "피드가 등록되었습니다.", new FeedResponse.Create(feedId));
    }

    @PutMapping(value = "/{feedId}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<Void> updateFeed(@PathVariable Long feedId, @Valid @ModelAttribute FeedRequest.Update req) {
        feedFacade.updateFeed(
                feedId,
                SecurityUtil.getCurrentMemberId(),
                req.content(),
                req.remainImgIdList(),
                req.clearRemainImages(),
                req.images(),
                req.vintageId(),
                req.clearVintage(),
                req.genreIds(),
                req.clearGenres()
        );
        return new ApiResponse<>(true, 200, "피드가 수정되었습니다.", null);
    }

    @DeleteMapping("/{feedId}")
    public ApiResponse<Void> deleteFeed(@PathVariable Long feedId) {
        feedFacade.deleteFeed(feedId, SecurityUtil.getCurrentMemberId());
        return new ApiResponse<>(true, 200, "피드가 삭제되었습니다.", null);
    }

    @PostMapping("/{feedId}/likes")
    public ApiResponse<FeedResponse.LikeStatus> likeFeed(@PathVariable Long feedId) {
        return new ApiResponse<>(
                true,
                200,
                "",
                FeedResponse.LikeStatus.from(feedFacade.likeFeed(feedId, SecurityUtil.getCurrentMemberId()))
        );
    }

    @DeleteMapping("/{feedId}/likes")
    public ApiResponse<FeedResponse.LikeStatus> unlikeFeed(@PathVariable Long feedId) {
        return new ApiResponse<>(
                true,
                200,
                "",
                FeedResponse.LikeStatus.from(feedFacade.unlikeFeed(feedId, SecurityUtil.getCurrentMemberId()))
        );
    }

    @PostMapping("/{feedId}/comments")
    public ApiResponse<FeedResponse.CommentCreate> createComment(
            @PathVariable Long feedId,
            @Valid @RequestBody FeedRequest.CreateComment req
    ) {
        FeedComment saved = feedFacade.createComment(
                feedId,
                SecurityUtil.getCurrentMemberId(),
                req.parentCommentId(),
                req.comment()
        );
        return new ApiResponse<>(
                true,
                200,
                "댓글이 등록되었습니다.",
                new FeedResponse.CommentCreate(saved.getFeedCommentId(), saved.getParentCommentId())
        );
    }

    @PutMapping("/{feedId}/comments/{commentId}")
    public ApiResponse<Void> updateComment(
            @PathVariable Long feedId,
            @PathVariable Long commentId,
            @Valid @RequestBody FeedRequest.UpdateComment req
    ) {
        feedFacade.updateComment(feedId, commentId, SecurityUtil.getCurrentMemberId(), req.comment());
        return new ApiResponse<>(true, 200, "댓글이 수정되었습니다.", null);
    }

    @DeleteMapping("/{feedId}/comments/{commentId}")
    public ApiResponse<Void> deleteComment(@PathVariable Long feedId, @PathVariable Long commentId) {
        feedFacade.deleteComment(feedId, commentId, SecurityUtil.getCurrentMemberId());
        return new ApiResponse<>(true, 200, "댓글이 삭제되었습니다.", null);
    }
}
