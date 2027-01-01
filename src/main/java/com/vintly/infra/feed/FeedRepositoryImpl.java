package com.vintly.infra.feed;

import com.vintly.domain.feed.dto.FeedInfo;
import com.vintly.domain.feed.entity.Feed;
import com.vintly.domain.feed.entity.FeedComment;
import com.vintly.domain.feed.entity.FeedGenre;
import com.vintly.domain.feed.entity.FeedImg;
import com.vintly.domain.feed.entity.FeedLike;
import com.vintly.domain.feed.repo.FeedRepository;
import com.vintly.domain.genre.dto.GenreInfo;
import com.vintly.domain.member.entity.Member;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Repository
@RequiredArgsConstructor
public class FeedRepositoryImpl implements FeedRepository {

    private final FeedJpaRepository feedJpaRepository;
    private final FeedImgJpaRepository feedImgJpaRepository;
    private final FeedGenreJpaRepository feedGenreJpaRepository;
    private final FeedLikeJpaRepository feedLikeJpaRepository;
    private final FeedCommentJpaRepository feedCommentJpaRepository;
    private final FeedQueryDslRepository feedQueryDslRepository;

    @Override
    public Feed save(Feed feed) {
        return feedJpaRepository.save(feed);
    }

    @Override
    public Optional<Feed> findById(Long feedId) {
        return feedJpaRepository.findById(feedId);
    }

    @Override
    public void delete(Feed feed) {
        feedJpaRepository.delete(feed);
    }

    @Override
    public long countByMemberId(Long memberId) {
        return feedJpaRepository.countByMember_MemberId(memberId);
    }

    @Override
    public long countAll() {
        return feedJpaRepository.count();
    }

    @Override
    public List<Feed> findExploreFeeds(Long lastId, Long genreId, Long vintageId, List<Long> excludedMemberIds, int limit) {
        return feedQueryDslRepository.findExploreFeeds(lastId, genreId, vintageId, excludedMemberIds, limit);
    }

    @Override
    public List<Feed> findFollowingFeeds(Long lastId, Collection<Long> authorIds, List<Long> excludedMemberIds, int limit) {
        return feedQueryDslRepository.findFollowingFeeds(lastId, authorIds, excludedMemberIds, limit);
    }

    @Override
    public List<Feed> findUserFeeds(Long memberId, Long lastId, int limit) {
        return feedQueryDslRepository.findUserFeeds(memberId, lastId, limit);
    }

    @Override
    public Page<FeedInfo.AdminSummary> findAdminFeeds(String keyword, Pageable pageable) {
        return feedQueryDslRepository.findAdminFeeds(keyword, pageable);
    }

    @Override
    public List<FeedImg> saveImages(List<FeedImg> images) {
        if (images == null || images.isEmpty()) return List.of();
        return feedImgJpaRepository.saveAll(images);
    }

    @Override
    public List<FeedImg> findImageEntitiesByFeedId(Long feedId) {
        return feedImgJpaRepository.findByFeed_FeedIdOrderBySortOrderAscFeedImgIdAsc(feedId);
    }

    @Override
    public Map<Long, List<FeedInfo.Image>> findImagesByFeedIds(Collection<Long> feedIds) {
        if (feedIds == null || feedIds.isEmpty()) return Map.of();
        List<FeedImg> rows = feedImgJpaRepository
                .findByFeed_FeedIdInOrderByFeed_FeedIdAscSortOrderAscFeedImgIdAsc(feedIds);
        Map<Long, List<FeedInfo.Image>> grouped = new LinkedHashMap<>();
        for (FeedImg img : rows) {
            Long id = img.getFeed().getFeedId();
            grouped.computeIfAbsent(id, k -> new ArrayList<>())
                    .add(new FeedInfo.Image(img.getFeedImgId(), img.getImgPath(), img.getSortOrder()));
        }
        return grouped;
    }

    @Override
    public void deleteImages(List<FeedImg> images) {
        if (images == null || images.isEmpty()) return;
        feedImgJpaRepository.deleteAll(images);
    }

    @Override
    public void deleteAllImagesByFeedId(Long feedId) {
        feedImgJpaRepository.deleteAllByFeedId(feedId);
    }

    @Override
    public void saveFeedGenres(List<FeedGenre> feedGenres) {
        if (feedGenres == null || feedGenres.isEmpty()) return;
        feedGenreJpaRepository.saveAll(feedGenres);
    }

    @Override
    public void deleteFeedGenresByFeedId(Long feedId) {
        feedGenreJpaRepository.deleteAllByFeedId(feedId);
    }

    @Override
    public void deleteFeedGenresByGenreId(Long genreId) {
        feedGenreJpaRepository.deleteAllByGenreId(genreId);
    }

    @Override
    public Map<Long, List<GenreInfo.Item>> findGenresByFeedIds(Collection<Long> feedIds) {
        return feedQueryDslRepository.findGenresByFeedIds(feedIds);
    }

    @Override
    public FeedLike saveLike(FeedLike like) {
        return feedLikeJpaRepository.save(like);
    }

    @Override
    public boolean existsLike(Long feedId, Long memberId) {
        return feedLikeJpaRepository.existsByFeed_FeedIdAndMember_MemberId(feedId, memberId);
    }

    @Override
    public void deleteLike(Long feedId, Long memberId) {
        feedLikeJpaRepository.deleteByFeedIdAndMemberId(feedId, memberId);
    }

    @Override
    public void deleteAllLikesByFeedId(Long feedId) {
        feedLikeJpaRepository.deleteAllByFeedId(feedId);
    }

    @Override
    public void deleteAllLikesByMember(Member member) {
        feedLikeJpaRepository.deleteAllByMember(member);
    }

    @Override
    public long countLikesByFeedId(Long feedId) {
        return feedLikeJpaRepository.countByFeed_FeedId(feedId);
    }

    @Override
    public Map<Long, Long> countLikesByFeedIds(Collection<Long> feedIds) {
        return feedQueryDslRepository.countLikesByFeedIds(feedIds);
    }

    @Override
    public Set<Long> findLikedFeedIds(Long memberId, Collection<Long> feedIds) {
        if (memberId == null || feedIds == null || feedIds.isEmpty()) return Set.of();
        return new HashSet<>(feedLikeJpaRepository.findLikedFeedIds(memberId, feedIds));
    }

    @Override
    public FeedComment saveComment(FeedComment comment) {
        return feedCommentJpaRepository.save(comment);
    }

    @Override
    public Optional<FeedComment> findCommentById(Long commentId) {
        return feedCommentJpaRepository.findById(commentId);
    }

    @Override
    public void deleteComment(FeedComment comment) {
        feedCommentJpaRepository.delete(comment);
    }

    @Override
    public void deleteAllCommentsByFeedId(Long feedId) {
        feedCommentJpaRepository.deleteAllByFeedId(feedId);
    }

    @Override
    public List<FeedInfo.Comment> findCommentsByFeedId(Long feedId, List<Long> excludedMemberIds) {
        return feedQueryDslRepository.findCommentsByFeedId(feedId, excludedMemberIds);
    }

    @Override
    public long countCommentsByFeedId(Long feedId) {
        return feedCommentJpaRepository.countByFeed_FeedId(feedId);
    }

    @Override
    public Map<Long, Long> countCommentsByFeedIds(Collection<Long> feedIds) {
        return feedQueryDslRepository.countCommentsByFeedIds(feedIds);
    }

    @Override
    public void anonymizeMemberInFeeds(Member member, String deletedNickname) {
        feedJpaRepository.anonymizeMember(member, deletedNickname);
    }

    @Override
    public void anonymizeMemberInComments(Member member, String deletedNickname) {
        feedCommentJpaRepository.anonymizeMember(member, deletedNickname);
    }
}
