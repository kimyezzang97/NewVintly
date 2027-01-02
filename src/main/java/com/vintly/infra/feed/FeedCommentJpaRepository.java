package com.vintly.infra.feed;

import com.vintly.domain.feed.entity.FeedComment;
import com.vintly.domain.member.entity.Member;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FeedCommentJpaRepository extends JpaRepository<FeedComment, Long> {

    long countByFeed_FeedId(Long feedId);

    @Modifying(flushAutomatically = true)
    @Query("DELETE FROM feedComment fc WHERE fc.feed.feedId = :feedId")
    void deleteAllByFeedId(@Param("feedId") Long feedId);

    @Modifying(flushAutomatically = true)
    @Query("UPDATE feedComment fc SET fc.authorNickname = :deletedNickname WHERE fc.member = :member")
    void anonymizeMember(@Param("member") Member member, @Param("deletedNickname") String deletedNickname);
}
