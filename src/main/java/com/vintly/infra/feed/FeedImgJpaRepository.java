package com.vintly.infra.feed;

import com.vintly.domain.feed.entity.FeedImg;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface FeedImgJpaRepository extends JpaRepository<FeedImg, Long> {

    List<FeedImg> findByFeed_FeedIdOrderBySortOrderAscFeedImgIdAsc(Long feedId);

    List<FeedImg> findByFeed_FeedIdInOrderByFeed_FeedIdAscSortOrderAscFeedImgIdAsc(Collection<Long> feedIds);

    @Modifying(flushAutomatically = true)
    @Query("DELETE FROM feedImg fi WHERE fi.feed.feedId = :feedId")
    void deleteAllByFeedId(@Param("feedId") Long feedId);
}
