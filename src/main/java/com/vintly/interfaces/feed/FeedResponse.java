package com.vintly.interfaces.feed;

import com.vintly.domain.feed.dto.FeedInfo;
import com.vintly.interfaces.genre.GenreResponse;

import java.time.LocalDateTime;
import java.util.List;

public class FeedResponse {

    public record Create(Long feedId) {}

    public record CommentCreate(Long commentId, Long parentCommentId) {}

    public record LikeStatus(boolean liked, long likeCount) {
        public static LikeStatus from(FeedInfo.LikeStatus info) {
            return new LikeStatus(info.liked(), info.likeCount());
        }
    }

    public record Image(Long feedImgId, String imgPath, int sortOrder) {
        public static Image from(FeedInfo.Image info) {
            return new Image(info.feedImgId(), info.imgPath(), info.sortOrder());
        }
    }

    public record ShopTag(Long vintageId, String name, String state, String district) {
        public static ShopTag from(FeedInfo.ShopTag info) {
            if (info == null) return null;
            return new ShopTag(info.vintageId(), info.name(), info.state(), info.district());
        }
    }

    public record Comment(
            Long commentId,
            Long parentCommentId,
            Long memberId,
            String nickname,
            String profileImgPath,
            String content,
            LocalDateTime createdAt,
            boolean edited
    ) {
        public static Comment from(FeedInfo.Comment info) {
            return new Comment(
                    info.commentId(),
                    info.parentCommentId(),
                    info.memberId(),
                    info.nickname(),
                    info.profileImgPath(),
                    info.content(),
                    info.createdAt(),
                    info.edited()
            );
        }
    }

    public record Summary(
            Long feedId,
            Long authorId,
            String authorNickname,
            String authorProfileImgPath,
            boolean authorFollowing,
            String content,
            ShopTag vintage,
            List<GenreResponse.Item> genres,
            List<Image> images,
            long likeCount,
            long commentCount,
            boolean liked,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {
        public static Summary from(FeedInfo.Summary info) {
            return new Summary(
                    info.feedId(),
                    info.authorId(),
                    info.authorNickname(),
                    info.authorProfileImgPath(),
                    info.authorFollowing(),
                    info.content(),
                    ShopTag.from(info.vintage()),
                    info.genres() != null ? info.genres().stream().map(GenreResponse.Item::from).toList() : List.of(),
                    info.images() != null ? info.images().stream().map(Image::from).toList() : List.of(),
                    info.likeCount(),
                    info.commentCount(),
                    info.liked(),
                    info.createdAt(),
                    info.updatedAt()
            );
        }
    }

    public record Detail(
            Long feedId,
            Long authorId,
            String authorNickname,
            String authorProfileImgPath,
            boolean authorFollowing,
            String content,
            ShopTag vintage,
            List<GenreResponse.Item> genres,
            List<Image> images,
            long likeCount,
            long commentCount,
            boolean liked,
            List<Comment> comments,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {
        public static Detail from(FeedInfo.Detail info) {
            return new Detail(
                    info.feedId(),
                    info.authorId(),
                    info.authorNickname(),
                    info.authorProfileImgPath(),
                    info.authorFollowing(),
                    info.content(),
                    ShopTag.from(info.vintage()),
                    info.genres() != null ? info.genres().stream().map(GenreResponse.Item::from).toList() : List.of(),
                    info.images() != null ? info.images().stream().map(Image::from).toList() : List.of(),
                    info.likeCount(),
                    info.commentCount(),
                    info.liked(),
                    info.comments() != null ? info.comments().stream().map(Comment::from).toList() : List.of(),
                    info.createdAt(),
                    info.updatedAt()
            );
        }
    }

    public record Slice(
            List<Summary> items,
            boolean hasNext,
            Long nextLastId
    ) {
        public static Slice from(FeedInfo.SliceResult info) {
            return new Slice(
                    info.items().stream().map(Summary::from).toList(),
                    info.hasNext(),
                    info.nextLastId()
            );
        }
    }
}
