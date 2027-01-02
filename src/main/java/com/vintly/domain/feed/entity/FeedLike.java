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
@Entity(name = "feedLike")
@Table(
        name = "feed_like",
        uniqueConstraints = @UniqueConstraint(name = "uk_feed_like", columnNames = {"feed_id", "member_id"})
)
public class FeedLike extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "feed_like_id")
    private Long feedLikeId;

    @Comment("피드 ID (물리 FK 없음)")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "feed_id", nullable = false, foreignKey = @ForeignKey(ConstraintMode.NO_CONSTRAINT))
    private Feed feed;

    @Comment("회원 ID (물리 FK 없음)")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_id", nullable = false, foreignKey = @ForeignKey(ConstraintMode.NO_CONSTRAINT))
    private Member member;

    public static FeedLike create(Feed feed, Member member) {
        if (feed == null || member == null) {
            throw new IllegalArgumentException("피드와 회원 정보가 필요합니다.");
        }
        FeedLike like = new FeedLike();
        like.feed = feed;
        like.member = member;
        return like;
    }
}
