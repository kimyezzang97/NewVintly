package com.vintly.domain.feed.dto;

import com.vintly.domain.genre.dto.GenreInfo;

import java.time.LocalDateTime;
import java.util.List;

public class FeedInfo {

    public record Image(
            Long feedImgId,
            String imgPath,
            int sortOrder
    ) {}

    public record ShopTag(
            Long vintageId,
            String name,
            String state,
            String district
    ) {}

    public record Comment(
            Long commentId,
            Long parentCommentId,
            Long memberId,
            String nickname,
            String profileImgPath,
            String content,
            LocalDateTime createdAt,
            boolean edited
    ) {}

    public record Summary(
            Long feedId,
            Long authorId,
            String authorNickname,
            String authorProfileImgPath,
            boolean authorFollowing,
            String content,
            ShopTag vintage,
            List<GenreInfo.Item> genres,
            List<Image> images,
            long likeCount,
            long commentCount,
            boolean liked,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {}

    public record Detail(
            Long feedId,
            Long authorId,
            String authorNickname,
            String authorProfileImgPath,
            boolean authorFollowing,
            String content,
            ShopTag vintage,
            List<GenreInfo.Item> genres,
            List<Image> images,
            long likeCount,
            long commentCount,
            boolean liked,
            List<Comment> comments,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {}

    public record SliceResult(
            List<Summary> items,
            boolean hasNext,
            Long nextLastId
    ) {}

    public record LikeStatus(
            boolean liked,
            long likeCount
    ) {}

    public record AdminSummary(
            Long feedId,
            Long authorId,
            String authorNickname,
            String content,
            String vintageName,
            LocalDateTime createdAt
    ) {}
}
