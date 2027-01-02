package com.vintly.domain.follow.entity;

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
@Entity(name = "memberFollow")
@Table(
        name = "member_follow",
        uniqueConstraints = @UniqueConstraint(name = "uk_member_follow", columnNames = {"follower_id", "following_id"})
)
public class MemberFollow extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "follow_id")
    private Long followId;

    @Comment("팔로우하는 회원 ID (물리 FK 없음)")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "follower_id", nullable = false, foreignKey = @ForeignKey(ConstraintMode.NO_CONSTRAINT))
    private Member follower;

    @Comment("팔로우 대상 회원 ID (물리 FK 없음)")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "following_id", nullable = false, foreignKey = @ForeignKey(ConstraintMode.NO_CONSTRAINT))
    private Member following;

    public static MemberFollow create(Member follower, Member following) {
        if (follower == null || following == null) {
            throw new IllegalArgumentException("팔로우 회원 정보가 필요합니다.");
        }
        if (follower.getMemberId() != null && follower.getMemberId().equals(following.getMemberId())) {
            throw new IllegalArgumentException("자기 자신은 팔로우할 수 없습니다.");
        }
        MemberFollow entity = new MemberFollow();
        entity.follower = follower;
        entity.following = following;
        return entity;
    }
}
