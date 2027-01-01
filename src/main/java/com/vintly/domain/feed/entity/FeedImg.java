package com.vintly.domain.feed.entity;

import com.vintly.domain.BaseEntity;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Comment;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@EntityListeners(AuditingEntityListener.class)
@Entity(name = "feedImg")
@Table(name = "feed_img")
public class FeedImg extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "feed_img_id")
    private Long feedImgId;

    @Comment("피드 ID (물리 FK 없음)")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "feed_id", nullable = false, foreignKey = @ForeignKey(ConstraintMode.NO_CONSTRAINT))
    private Feed feed;

    @Comment("이미지 URL")
    @Column(name = "img_path", nullable = false, length = 500)
    private String imgPath;

    @Comment("이미지 정렬 순서")
    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    public static FeedImg create(Feed feed, String imgPath, int sortOrder) {
        if (feed == null) {
            throw new IllegalArgumentException("피드 정보가 필요합니다.");
        }
        if (imgPath == null || imgPath.isBlank()) {
            throw new IllegalArgumentException("이미지 경로가 필요합니다.");
        }
        FeedImg img = new FeedImg();
        img.feed = feed;
        img.imgPath = imgPath.trim();
        img.sortOrder = Math.max(0, sortOrder);
        return img;
    }
}
