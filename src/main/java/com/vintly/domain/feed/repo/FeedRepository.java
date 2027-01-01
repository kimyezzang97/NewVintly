package com.vintly.domain.feed.repo;

import com.vintly.domain.feed.dto.FeedInfo;
import com.vintly.domain.feed.entity.Feed;
import com.vintly.domain.feed.entity.FeedComment;
import com.vintly.domain.feed.entity.FeedGenre;
import com.vintly.domain.feed.entity.FeedImg;
import com.vintly.domain.feed.entity.FeedLike;
import com.vintly.domain.genre.dto.GenreInfo;
import com.vintly.domain.member.entity.Member;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public interface FeedRepository {

    Feed save(Feed feed);

    Optional<Feed> findById(Long feedId);

    void delete(Feed feed);

    long countByMemberId(Long memberId);

    long countAll();

    List<Feed> findExploreFeeds(Long lastId, Long genreId, Long vintageId, List<Long> excludedMemberIds, int limit);

    List<Feed> findFollowingFeeds(Long lastId, Collection<Long> authorIds, List<Long> excludedMemberIds, int limit);

    List<Feed> findUserFeeds(Long memberId, Long lastId, int limit);

    Page<FeedInfo.AdminSummary> findAdminFeeds(String keyword, Pageable pageable);

    // Images
    List<FeedImg> saveImages(List<FeedImg> images);

    List<FeedImg> findImageEntitiesByFeedId(Long feedId);

    Map<Long, List<FeedInfo.Image>> findImagesByFeedIds(Collection<Long> feedIds);

    void deleteImages(List<FeedImg> images);

    void deleteAllImagesByFeedId(Long feedId);

    // Genres
    void saveFeedGenres(List<FeedGenre> feedGenres);

    void deleteFeedGenresByFeedId(Long feedId);

    void deleteFeedGenresByGenreId(Long genreId);

    Map<Long, List<GenreInfo.Item>> findGenresByFeedIds(Collection<Long> feedIds);

    // Likes
    FeedLike saveLike(FeedLike like);

    boolean existsLike(Long feedId, Long memberId);

    void deleteLike(Long feedId, Long memberId);

    void deleteAllLikesByFeedId(Long feedId);

    void deleteAllLikesByMember(Member member);

    long countLikesByFeedId(Long feedId);

    Map<Long, Long> countLikesByFeedIds(Collection<Long> feedIds);

    Set<Long> findLikedFeedIds(Long memberId, Collection<Long> feedIds);

    // Comments
    FeedComment saveComment(FeedComment comment);

    Optional<FeedComment> findCommentById(Long commentId);

    void deleteComment(FeedComment comment);

    void deleteAllCommentsByFeedId(Long feedId);

    List<FeedInfo.Comment> findCommentsByFeedId(Long feedId, List<Long> excludedMemberIds);

    long countCommentsByFeedId(Long feedId);

    Map<Long, Long> countCommentsByFeedIds(Collection<Long> feedIds);

    // Withdrawal anonymization
    void anonymizeMemberInFeeds(Member member, String deletedNickname);

    void anonymizeMemberInComments(Member member, String deletedNickname);
}
