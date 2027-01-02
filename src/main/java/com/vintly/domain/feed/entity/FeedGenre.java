package com.vintly.domain.feed.entity;

import com.vintly.domain.BaseEntity;
import com.vintly.domain.genre.entity.Genre;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Comment;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@EntityListeners(AuditingEntityListener.class)
@Entity(name = "feedGenre")
@Table(
        name = "feed_genre",
        uniqueConstraints = @UniqueConstraint(name = "uk_feed_genre", columnNames = {"feed_id", "genre_id"})
)
public class FeedGenre extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "feed_genre_id")
    private Long feedGenreId;

    @Comment("피드 ID (물리 FK 없음)")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "feed_id", nullable = false, foreignKey = @ForeignKey(ConstraintMode.NO_CONSTRAINT))
    private Feed feed;

    @Comment("장르 ID (물리 FK 없음)")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "genre_id", nullable = false, foreignKey = @ForeignKey(ConstraintMode.NO_CONSTRAINT))
    private Genre genre;

    public static FeedGenre create(Feed feed, Genre genre) {
        if (feed == null || genre == null) {
            throw new IllegalArgumentException("피드와 장르 정보가 필요합니다.");
        }
        FeedGenre fg = new FeedGenre();
        fg.feed = feed;
        fg.genre = genre;
        return fg;
    }
}
