package com.vintly.domain.feed.entity;

import com.vintly.domain.BaseEntity;
import com.vintly.domain.member.entity.Member;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Comment;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@EntityListeners(AuditingEntityListener.class)
@Entity(name = "feedComment")
@Table(name = "feed_comment")
public class FeedComment extends BaseEntity {

    public static final int MAX_CONTENT_LENGTH = 500;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "feed_comment_id")
    private Long feedCommentId;

    @Comment("피드 ID (물리 FK 없음)")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "feed_id", nullable = false, foreignKey = @ForeignKey(ConstraintMode.NO_CONSTRAINT))
    private Feed feed;

    @Comment("작성자 ID (탈퇴 시 익명화)")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_id", nullable = false, foreignKey = @ForeignKey(ConstraintMode.NO_CONSTRAINT))
    private Member member;

    @Comment("작성 당시 닉네임")
    @Column(name = "author_nickname", nullable = false, length = 30)
    private String authorNickname;

    @Comment("부모 댓글 ID (0이면 최상위)")
    @Column(name = "parent_comment_id", nullable = false)
    private Long parentCommentId = 0L;

    @Comment("댓글 내용")
    @Column(name = "content", nullable = false, length = MAX_CONTENT_LENGTH)
    private String content;

    public static FeedComment create(Feed feed, Member member, Long parentCommentId, String content) {
        if (feed == null || member == null) {
            throw new IllegalArgumentException("피드와 회원 정보가 필요합니다.");
        }
        String normalized = normalizeContent(content);
        FeedComment comment = new FeedComment();
        comment.feed = feed;
        comment.member = member;
        comment.authorNickname = member.getNickname();
        comment.parentCommentId = parentCommentId != null && parentCommentId > 0 ? parentCommentId : 0L;
        comment.content = normalized;
        return comment;
    }

    public void updateContent(String content) {
        this.content = normalizeContent(content);
    }

    private static String normalizeContent(String content) {
        if (content == null || content.trim().isEmpty()) {
            throw new IllegalArgumentException("댓글 내용을 입력해주세요.");
        }
        String trimmed = content.trim();
        if (trimmed.length() > MAX_CONTENT_LENGTH) {
            throw new IllegalArgumentException("댓글은 " + MAX_CONTENT_LENGTH + "자 이하로 입력해주세요.");
        }
        return trimmed;
    }
}
