package com.vintly.infra.feed;

import com.vintly.domain.feed.entity.FeedGenre;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FeedGenreJpaRepository extends JpaRepository<FeedGenre, Long> {

    @Modifying(flushAutomatically = true)
    @Query("DELETE FROM feedGenre fg WHERE fg.feed.feedId = :feedId")
    void deleteAllByFeedId(@Param("feedId") Long feedId);

    @Modifying(flushAutomatically = true)
    @Query("DELETE FROM feedGenre fg WHERE fg.genre.genreId = :genreId")
    void deleteAllByGenreId(@Param("genreId") Long genreId);
}
