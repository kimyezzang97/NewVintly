package com.vintly.infra.feed;

import com.vintly.domain.feed.entity.Feed;
import com.vintly.domain.member.entity.Member;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FeedJpaRepository extends JpaRepository<Feed, Long> {

    long countByMember_MemberId(Long memberId);

    @Modifying(flushAutomatically = true)
    @Query("UPDATE feed f SET f.authorNickname = :deletedNickname WHERE f.member = :member")
    void anonymizeMember(@Param("member") Member member, @Param("deletedNickname") String deletedNickname);
}
