package com.vintly.domain.board.dto;

import java.time.LocalDateTime;
import java.util.List;

public class BoardInfo {

    public record BoardSummary(
            Long boardId,
            Long memberId,
            String authorNickname,
            String authorProfileImgPath,
            String title,
            Integer viewCount,
            Long likeCount,
            Long commentCount,
            String thumbnailPath,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {
        public BoardSummary(
                Long boardId,
                Long memberId,
                String authorNickname,
                String title,
                Integer viewCount,
                Long likeCount,
                Long commentCount,
                String thumbnailPath,
                LocalDateTime createdAt,
                LocalDateTime updatedAt
        ) {
            this(boardId, memberId, authorNickname, null, title, viewCount, likeCount, commentCount, thumbnailPath, createdAt, updatedAt);
        }
    }

    public record BoardDetail(
            Long boardId,
            Long memberId,
            String authorNickname,
            String authorProfileImgPath,
            String title,
            String content,
            int viewCount,
            long likeCount,
            boolean liked,
            List<BoardImgInfo> imgList,
            List<Comment> comments,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {
        public BoardDetail(
                Long boardId,
                Long memberId,
                String authorNickname,
                String title,
                String content,
                int viewCount,
                long likeCount,
                boolean liked,
                List<BoardImgInfo> imgList,
                List<Comment> comments,
                LocalDateTime createdAt,
                LocalDateTime updatedAt
        ) {
            this(boardId, memberId, authorNickname, null, title, content, viewCount, likeCount, liked, imgList, comments, createdAt, updatedAt);
        }
    }

    public record BoardImgInfo(
            Long boardImgId,
            String imgPath,
            int sortOrder
    ) {}

    public record Comment(
            Long commentId,
            Long parentId,
            Long memberId,
            String authorNickname,
            String authorProfileImgPath,
            String content,
            LocalDateTime createdAt,
            boolean edited
    ) {
        public Comment(
                Long commentId,
                Long parentId,
                Long memberId,
                String authorNickname,
                String content,
                LocalDateTime createdAt,
                boolean edited
        ) {
            this(commentId, parentId, memberId, authorNickname, null, content, createdAt, edited);
        }
    }
}
