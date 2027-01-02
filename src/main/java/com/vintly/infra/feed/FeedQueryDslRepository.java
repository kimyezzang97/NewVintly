package com.vintly.infra.feed;

import com.querydsl.core.Tuple;
import com.querydsl.core.types.Projections;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.jpa.JPAExpressions;
import com.querydsl.jpa.impl.JPAQuery;
import com.querydsl.jpa.impl.JPAQueryFactory;
import com.vintly.domain.feed.dto.FeedInfo;
import com.vintly.domain.feed.entity.Feed;
import com.vintly.domain.genre.dto.GenreInfo;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.support.PageableExecutionUtils;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.vintly.domain.feed.entity.QFeed.feed;
import static com.vintly.domain.feed.entity.QFeedComment.feedComment;
import static com.vintly.domain.feed.entity.QFeedGenre.feedGenre;
import static com.vintly.domain.feed.entity.QFeedLike.feedLike;
import static com.vintly.domain.genre.entity.QGenre.genre;
import static com.vintly.domain.member.entity.QMember.member;
import static com.vintly.domain.vintage.entity.QVintage.vintage;

@Repository
@RequiredArgsConstructor
public class FeedQueryDslRepository {

    private final JPAQueryFactory queryFactory;

    public List<Feed> findExploreFeeds(
            Long lastId,
            Long genreId,
            Long vintageId,
            List<Long> excludedMemberIds,
            int limit
    ) {
        return queryFactory
                .selectFrom(feed)
                .leftJoin(feed.member, member).fetchJoin()
                .leftJoin(feed.vintage, vintage).fetchJoin()
                .where(
                        ltLastId(lastId),
                        hasGenre(genreId),
                        eqVintageId(vintageId),
                        notInExcludedAuthors(excludedMemberIds)
                )
                .orderBy(feed.feedId.desc())
                .limit(limit)
                .fetch();
    }

    public List<Feed> findFollowingFeeds(
            Long lastId,
            Collection<Long> authorIds,
            List<Long> excludedMemberIds,
            int limit
    ) {
        if (authorIds == null || authorIds.isEmpty()) {
            return List.of();
        }
        return queryFactory
                .selectFrom(feed)
                .leftJoin(feed.member, member).fetchJoin()
                .leftJoin(feed.vintage, vintage).fetchJoin()
                .where(
                        ltLastId(lastId),
                        feed.member.memberId.in(authorIds),
                        notInExcludedAuthors(excludedMemberIds)
                )
                .orderBy(feed.feedId.desc())
                .limit(limit)
                .fetch();
    }

    public List<Feed> findUserFeeds(Long memberId, Long lastId, int limit) {
        return queryFactory
                .selectFrom(feed)
                .leftJoin(feed.member, member).fetchJoin()
                .leftJoin(feed.vintage, vintage).fetchJoin()
                .where(
                        feed.member.memberId.eq(memberId),
                        ltLastId(lastId)
                )
                .orderBy(feed.feedId.desc())
                .limit(limit)
                .fetch();
    }

    public Page<FeedInfo.AdminSummary> findAdminFeeds(String keyword, Pageable pageable) {
        List<FeedInfo.AdminSummary> content = queryFactory
                .select(Projections.constructor(
                        FeedInfo.AdminSummary.class,
                        feed.feedId,
                        member.memberId,
                        feed.authorNickname,
                        feed.content,
                        vintage.name,
                        feed.createdAt
                ))
                .from(feed)
                .leftJoin(feed.member, member)
                .leftJoin(feed.vintage, vintage)
                .where(containsKeyword(keyword))
                .orderBy(feed.feedId.desc())
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize())
                .fetch();

        JPAQuery<Long> countQuery = queryFactory
                .select(feed.count())
                .from(feed)
                .leftJoin(feed.vintage, vintage)
                .where(containsKeyword(keyword));

        return PageableExecutionUtils.getPage(content, pageable, countQuery::fetchOne);
    }

    public Map<Long, List<GenreInfo.Item>> findGenresByFeedIds(Collection<Long> feedIds) {
        if (feedIds == null || feedIds.isEmpty()) {
            return Map.of();
        }
        List<Tuple> rows = queryFactory
                .select(feedGenre.feed.feedId, genre.genreId, genre.name, genre.sortOrder)
                .from(feedGenre)
                .join(feedGenre.genre, genre)
                .where(feedGenre.feed.feedId.in(feedIds))
                .orderBy(genre.sortOrder.asc(), genre.genreId.asc())
                .fetch();

        Map<Long, List<GenreInfo.Item>> grouped = new LinkedHashMap<>();
        for (Tuple row : rows) {
            Long fId = row.get(feedGenre.feed.feedId);
            GenreInfo.Item item = new GenreInfo.Item(
                    row.get(genre.genreId),
                    row.get(genre.name),
                    row.get(genre.sortOrder) != null ? row.get(genre.sortOrder) : 0
            );
            grouped.computeIfAbsent(fId, k -> new ArrayList<>()).add(item);
        }
        return grouped;
    }

    public Map<Long, Long> countLikesByFeedIds(Collection<Long> feedIds) {
        if (feedIds == null || feedIds.isEmpty()) {
            return Map.of();
        }
        List<Tuple> rows = queryFactory
                .select(feedLike.feed.feedId, feedLike.count())
                .from(feedLike)
                .where(feedLike.feed.feedId.in(feedIds))
                .groupBy(feedLike.feed.feedId)
                .fetch();

        Map<Long, Long> counts = new LinkedHashMap<>();
        for (Tuple row : rows) {
            Long id = row.get(feedLike.feed.feedId);
            Long cnt = row.get(feedLike.count());
            counts.put(id, cnt != null ? cnt : 0L);
        }
        return counts;
    }

    public Map<Long, Long> countCommentsByFeedIds(Collection<Long> feedIds) {
        if (feedIds == null || feedIds.isEmpty()) {
            return Map.of();
        }
        List<Tuple> rows = queryFactory
                .select(feedComment.feed.feedId, feedComment.count())
                .from(feedComment)
                .where(feedComment.feed.feedId.in(feedIds))
                .groupBy(feedComment.feed.feedId)
                .fetch();

        Map<Long, Long> counts = new LinkedHashMap<>();
        for (Tuple row : rows) {
            Long id = row.get(feedComment.feed.feedId);
            Long cnt = row.get(feedComment.count());
            counts.put(id, cnt != null ? cnt : 0L);
        }
        return counts;
    }

    public List<FeedInfo.Comment> findCommentsByFeedId(Long feedId, List<Long> excludedMemberIds) {
        List<Tuple> rows = queryFactory
                .select(
                        feedComment.feedCommentId,
                        feedComment.parentCommentId,
                        member.memberId,
                        feedComment.authorNickname,
                        member.nickname,
                        member.profileImgPath,
                        feedComment.content,
                        feedComment.createdAt,
                        feedComment.updatedAt
                )
                .from(feedComment)
                .leftJoin(feedComment.member, member)
                .where(
                        feedComment.feed.feedId.eq(feedId),
                        notInExcludedCommenters(excludedMemberIds)
                )
                .orderBy(feedComment.feedCommentId.asc())
                .fetch();

        return rows.stream().map(row -> {
            Long commentId = row.get(feedComment.feedCommentId);
            Long parentId = row.get(feedComment.parentCommentId);
            Long mId = row.get(member.memberId);
            String liveNickname = row.get(member.nickname);
            String fallbackNickname = row.get(feedComment.authorNickname);
            String nickname = (liveNickname != null && !liveNickname.isBlank()) ? liveNickname : fallbackNickname;
            String profileImg = row.get(member.profileImgPath);
            String content = row.get(feedComment.content);
            var createdAt = row.get(feedComment.createdAt);
            var updatedAt = row.get(feedComment.updatedAt);
            boolean edited = createdAt != null && updatedAt != null && updatedAt.isAfter(createdAt.plusSeconds(1));
            return new FeedInfo.Comment(
                    commentId,
                    parentId != null ? parentId : 0L,
                    mId != null ? mId : 0L,
                    nickname,
                    profileImg,
                    content,
                    createdAt,
                    edited
            );
        }).toList();
    }

    private BooleanExpression ltLastId(Long lastId) {
        return (lastId != null && lastId > 0) ? feed.feedId.lt(lastId) : null;
    }

    private BooleanExpression eqVintageId(Long vintageId) {
        return (vintageId != null && vintageId > 0) ? feed.vintage.vintageId.eq(vintageId) : null;
    }

    private BooleanExpression hasGenre(Long genreId) {
        if (genreId == null || genreId <= 0) {
            return null;
        }
        return JPAExpressions
                .selectOne()
                .from(feedGenre)
                .where(
                        feedGenre.feed.feedId.eq(feed.feedId),
                        feedGenre.genre.genreId.eq(genreId)
                )
                .exists();
    }

    private BooleanExpression notInExcludedAuthors(List<Long> excludedIds) {
        return (excludedIds != null && !excludedIds.isEmpty())
                ? feed.member.memberId.notIn(excludedIds)
                : null;
    }

    private BooleanExpression notInExcludedCommenters(List<Long> excludedIds) {
        return (excludedIds != null && !excludedIds.isEmpty())
                ? feedComment.member.memberId.notIn(excludedIds)
                : null;
    }

    private BooleanExpression containsKeyword(String keyword) {
        if (!StringUtils.hasText(keyword)) {
            return null;
        }
        String trimmed = keyword.trim();
        return feed.content.containsIgnoreCase(trimmed)
                .or(feed.authorNickname.containsIgnoreCase(trimmed))
                .or(vintage.name.containsIgnoreCase(trimmed));
    }
}
