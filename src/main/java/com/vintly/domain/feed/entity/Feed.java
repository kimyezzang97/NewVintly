package com.vintly.domain.feed.entity;

import com.vintly.domain.BaseEntity;
import com.vintly.domain.member.entity.Member;
import com.vintly.domain.vintage.entity.Vintage;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Comment;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@EntityListeners(AuditingEntityListener.class)
@Entity(name = "feed")
@Table(name = "feed")
public class Feed extends BaseEntity {

    public static final int MAX_CONTENT_LENGTH = 1000;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "feed_id")
    private Long feedId;

    @Comment("작성자 ID (탈퇴 시 익명화)")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_id", nullable = false, foreignKey = @ForeignKey(ConstraintMode.NO_CONSTRAINT))
    private Member member;

    @Comment("작성 당시 닉네임")
    @Column(name = "author_nickname", nullable = false, length = 30)
    private String authorNickname;

    @Comment("피드 캡션/본문")
    @Column(name = "content", nullable = false, length = MAX_CONTENT_LENGTH)
    private String content;

    @Comment("방문 빈티지 매장 ID (선택, 물리 FK 없음)")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "vintage_id", foreignKey = @ForeignKey(ConstraintMode.NO_CONSTRAINT))
    private Vintage vintage;

    public static Feed create(Member member, String content, Vintage vintage) {
        if (member == null) {
            throw new IllegalArgumentException("작성자 정보가 필요합니다.");
        }
        String normalized = normalizeContent(content);
        Feed feed = new Feed();
        feed.member = member;
        feed.authorNickname = member.getNickname();
        feed.content = normalized;
        feed.vintage = vintage;
        return feed;
    }

    public void update(String content, Vintage vintage) {
        this.content = normalizeContent(content);
        this.vintage = vintage;
    }

    private static String normalizeContent(String content) {
        if (content == null || content.trim().isEmpty()) {
            throw new IllegalArgumentException("피드 내용을 입력해주세요.");
        }
        String trimmed = content.trim();
        if (trimmed.length() > MAX_CONTENT_LENGTH) {
            throw new IllegalArgumentException("피드 내용은 " + MAX_CONTENT_LENGTH + "자 이하로 입력해주세요.");
        }
        return trimmed;
    }
}
