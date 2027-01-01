package com.vintly.infra.feed;

import com.vintly.domain.feed.entity.FeedLike;
import com.vintly.domain.member.entity.Member;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface FeedLikeJpaRepository extends JpaRepository<FeedLike, Long> {

    boolean existsByFeed_FeedIdAndMember_MemberId(Long feedId, Long memberId);

    long countByFeed_FeedId(Long feedId);

    @Query("SELECT fl.feed.feedId FROM feedLike fl WHERE fl.member.memberId = :memberId AND fl.feed.feedId IN :feedIds")
    List<Long> findLikedFeedIds(@Param("memberId") Long memberId, @Param("feedIds") Collection<Long> feedIds);

    @Modifying(flushAutomatically = true)
    @Query("DELETE FROM feedLike fl WHERE fl.feed.feedId = :feedId AND fl.member.memberId = :memberId")
    void deleteByFeedIdAndMemberId(@Param("feedId") Long feedId, @Param("memberId") Long memberId);

    @Modifying(flushAutomatically = true)
    @Query("DELETE FROM feedLike fl WHERE fl.feed.feedId = :feedId")
    void deleteAllByFeedId(@Param("feedId") Long feedId);

    @Modifying(flushAutomatically = true)
    @Query("DELETE FROM feedLike fl WHERE fl.member = :member")
    void deleteAllByMember(@Param("member") Member member);
}
