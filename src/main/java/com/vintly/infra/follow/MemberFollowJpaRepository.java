package com.vintly.infra.follow;

import com.vintly.domain.follow.entity.MemberFollow;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface MemberFollowJpaRepository extends JpaRepository<MemberFollow, Long> {

    boolean existsByFollower_MemberIdAndFollowing_MemberId(Long followerId, Long followingId);

    long countByFollowing_MemberId(Long followingId);

    long countByFollower_MemberId(Long followerId);

    @Query("SELECT f.following.memberId FROM memberFollow f WHERE f.follower.memberId = :followerId")
    List<Long> findFollowingIdsByFollowerId(@Param("followerId") Long followerId);

    @Query("SELECT f.following.memberId FROM memberFollow f WHERE f.follower.memberId = :followerId AND f.following.memberId IN :targetIds")
    List<Long> findFollowingIdsByFollowerIdAndTargetIds(
            @Param("followerId") Long followerId,
            @Param("targetIds") Collection<Long> targetIds
    );

    @Modifying(flushAutomatically = true)
    @Query("DELETE FROM memberFollow f WHERE f.follower.memberId = :followerId AND f.following.memberId = :followingId")
    void deleteByFollowerIdAndFollowingId(
            @Param("followerId") Long followerId,
            @Param("followingId") Long followingId
    );

    @Modifying(flushAutomatically = true)
    @Query("DELETE FROM memberFollow f WHERE (f.follower.memberId = :a AND f.following.memberId = :b) OR (f.follower.memberId = :b AND f.following.memberId = :a)")
    void deleteBetween(@Param("a") Long memberAId, @Param("b") Long memberBId);

    @Modifying(flushAutomatically = true)
    @Query("DELETE FROM memberFollow f WHERE f.follower.memberId = :memberId OR f.following.memberId = :memberId")
    void deleteAllByMemberId(@Param("memberId") Long memberId);
}
