package com.vintly.application.feed;

import com.vintly.domain.block.service.MemberBlockService;
import com.vintly.domain.feed.dto.FeedInfo;
import com.vintly.domain.feed.entity.Feed;
import com.vintly.domain.feed.entity.FeedComment;
import com.vintly.domain.feed.entity.FeedGenre;
import com.vintly.domain.feed.entity.FeedImg;
import com.vintly.domain.feed.entity.FeedLike;
import com.vintly.domain.feed.repo.FeedRepository;
import com.vintly.domain.follow.service.MemberFollowService;
import com.vintly.domain.genre.dto.GenreInfo;
import com.vintly.domain.genre.entity.Genre;
import com.vintly.domain.genre.repo.GenreRepository;
import com.vintly.domain.genre.service.GenreService;
import com.vintly.domain.img.service.ImgService;
import com.vintly.domain.img.service.ImgTransactionHelper;
import com.vintly.domain.member.entity.Member;
import com.vintly.domain.member.repo.MemberRepository;
import com.vintly.domain.vintage.entity.Vintage;
import com.vintly.domain.vintage.repo.VintageRepository;
import com.vintly.interfaces.block.MemberBlockException;
import com.vintly.interfaces.member.MemberException;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@Component
@RequiredArgsConstructor
public class FeedFacade {

    public static final int MAX_IMAGE_COUNT = 5;
    public static final int DEFAULT_PAGE_SIZE = 12;
    public static final int MAX_PAGE_SIZE = 30;

    private final FeedRepository feedRepository;
    private final MemberRepository memberRepository;
    private final VintageRepository vintageRepository;
    private final GenreRepository genreRepository;
    private final ImgService imgService;
    private final MemberBlockService memberBlockService;
    private final MemberFollowService memberFollowService;

    @Transactional(readOnly = true)
    public FeedInfo.SliceResult getExploreFeeds(
            Long lastId,
            int size,
            Long genreId,
            Long vintageId,
            Long viewerId
    ) {
        int safeSize = normalizeSize(size);
        List<Long> blockedIds = viewerId != null ? memberBlockService.findBlockedIds(viewerId) : List.of();
        List<Feed> rows = feedRepository.findExploreFeeds(lastId, genreId, vintageId, blockedIds, safeSize + 1);
        return buildSlice(rows, safeSize, viewerId);
    }

    @Transactional(readOnly = true)
    public FeedInfo.SliceResult getFollowingFeeds(Long lastId, int size, Long viewerId) {
        int safeSize = normalizeSize(size);
        List<Long> blockedIds = memberBlockService.findBlockedIds(viewerId);
        List<Long> followingIds = new ArrayList<>(memberFollowService.findFollowingIds(viewerId));
        followingIds.add(viewerId);

        List<Feed> rows = feedRepository.findFollowingFeeds(lastId, followingIds, blockedIds, safeSize + 1);
        return buildSlice(rows, safeSize, viewerId);
    }

    @Transactional(readOnly = true)
    public FeedInfo.SliceResult getUserFeeds(Long targetMemberId, Long lastId, int size, Long viewerId) {
        int safeSize = normalizeSize(size);
        if (viewerId != null && !viewerId.equals(targetMemberId)) {
            List<Long> blockedIds = memberBlockService.findBlockedIds(viewerId);
            if (blockedIds.contains(targetMemberId)) {
                return new FeedInfo.SliceResult(List.of(), false, null);
            }
        }
        List<Feed> rows = feedRepository.findUserFeeds(targetMemberId, lastId, safeSize + 1);
        return buildSlice(rows, safeSize, viewerId);
    }

    @Transactional(readOnly = true)
    public FeedInfo.Detail getFeedDetail(Long feedId, Long viewerId) {
        Feed feed = feedRepository.findById(feedId)
                .orElseThrow(() -> new EntityNotFoundException("해당 피드를 찾을 수 없습니다."));
        List<Long> blockedIds = viewerId != null ? memberBlockService.findBlockedIds(viewerId) : List.of();

        List<FeedInfo.Image> images = feedRepository.findImagesByFeedIds(List.of(feedId))
                .getOrDefault(feedId, List.of());
        List<GenreInfo.Item> genres = feedRepository.findGenresByFeedIds(List.of(feedId))
                .getOrDefault(feedId, List.of());
        long likeCount = feedRepository.countLikesByFeedId(feedId);
        boolean liked = viewerId != null && feedRepository.existsLike(feedId, viewerId);
        List<FeedInfo.Comment> comments = feedRepository.findCommentsByFeedId(feedId, blockedIds);

        AuthorMeta author = resolveAuthor(feed);
        boolean following = viewerId != null
                && author.memberId() > 0
                && memberFollowService.isFollowing(viewerId, author.memberId());

        return new FeedInfo.Detail(
                feed.getFeedId(),
                author.memberId(),
                author.nickname(),
                author.profileImgPath(),
                following,
                feed.getContent(),
                resolveShopTag(feed),
                genres,
                images,
                likeCount,
                comments.size(),
                liked,
                comments,
                feed.getCreatedAt(),
                feed.getUpdatedAt()
        );
    }

    @Transactional(rollbackFor = Exception.class)
    public Long createFeed(
            Long memberId,
            String content,
            List<MultipartFile> images,
            Long vintageId,
            List<Long> genreIds
    ) {
        List<MultipartFile> files = filterNonEmpty(images);
        if (files.isEmpty()) {
            throw new IllegalArgumentException("피드 사진은 최소 1장 이상 첨부해주세요.");
        }
        if (files.size() > MAX_IMAGE_COUNT) {
            throw new IllegalArgumentException("피드 사진은 최대 " + MAX_IMAGE_COUNT + "장까지 업로드할 수 있습니다.");
        }

        Member member = memberRepository.findById(memberId)
                .orElseThrow(MemberException.MemberNotFoundException::new);
        Vintage vintage = resolveOptionalVintage(vintageId);
        List<Genre> resolvedGenres = resolveDistinctGenres(genreIds);

        List<String> uploadedUrls = imgService.uploadImgList(files, "feed");
        ImgTransactionHelper.deleteOnRollback(imgService, uploadedUrls);

        Feed saved = feedRepository.save(Feed.create(member, content, vintage));

        List<FeedImg> imgEntities = new ArrayList<>(uploadedUrls.size());
        for (int i = 0; i < uploadedUrls.size(); i++) {
            imgEntities.add(FeedImg.create(saved, uploadedUrls.get(i), i));
        }
        feedRepository.saveImages(imgEntities);

        if (!resolvedGenres.isEmpty()) {
            List<FeedGenre> fgEntities = resolvedGenres.stream()
                    .map(g -> FeedGenre.create(saved, g))
                    .toList();
            feedRepository.saveFeedGenres(fgEntities);
        }

        return saved.getFeedId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateFeed(
            Long feedId,
            Long memberId,
            String content,
            List<Long> remainImgIdList,
            List<MultipartFile> newImages,
            Long vintageId,
            Boolean clearVintage,
            List<Long> genreIds
    ) {
        updateFeed(feedId, memberId, content, remainImgIdList, false, newImages, vintageId, clearVintage, genreIds, false);
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateFeed(
            Long feedId,
            Long memberId,
            String content,
            List<Long> remainImgIdList,
            Boolean clearRemainImages,
            List<MultipartFile> newImages,
            Long vintageId,
            Boolean clearVintage,
            List<Long> genreIds,
            Boolean clearGenres
    ) {
        Feed feed = feedRepository.findById(feedId)
                .orElseThrow(() -> new EntityNotFoundException("해당 피드를 찾을 수 없습니다."));
        ensureAuthor(feed, memberId);

        List<FeedImg> existingImages = feedRepository.findImageEntitiesByFeedId(feedId);
        List<MultipartFile> newFiles = filterNonEmpty(newImages);

        Set<Long> keepIdSet = new LinkedHashSet<>();
        if (Boolean.TRUE.equals(clearRemainImages)) {
            // 기존 이미지를 전부 제거하고 새 이미지로 교체
        } else if (remainImgIdList != null) {
            keepIdSet.addAll(remainImgIdList);
        } else {
            for (FeedImg img : existingImages) {
                keepIdSet.add(img.getFeedImgId());
            }
        }

        List<FeedImg> toKeep = existingImages.stream()
                .filter(img -> keepIdSet.contains(img.getFeedImgId()))
                .toList();
        List<FeedImg> toRemove = existingImages.stream()
                .filter(img -> !keepIdSet.contains(img.getFeedImgId()))
                .toList();

        int totalCount = toKeep.size() + newFiles.size();
        if (totalCount == 0) {
            throw new IllegalArgumentException("피드 사진은 최소 1장 이상 유지하거나 첨부해주세요.");
        }
        if (totalCount > MAX_IMAGE_COUNT) {
            throw new IllegalArgumentException("피드 사진은 최대 " + MAX_IMAGE_COUNT + "장까지 업로드할 수 있습니다.");
        }

        Vintage nextVintage;
        if (Boolean.TRUE.equals(clearVintage)) {
            nextVintage = null;
        } else if (vintageId != null) {
            nextVintage = resolveOptionalVintage(vintageId);
        } else {
            nextVintage = feed.getVintage();
        }

        List<Genre> nextGenres;
        if (Boolean.TRUE.equals(clearGenres)) {
            nextGenres = List.of();
        } else if (genreIds != null) {
            nextGenres = resolveDistinctGenres(genreIds);
        } else {
            nextGenres = null;
        }

        List<String> uploadedUrls = List.of();
        if (!newFiles.isEmpty()) {
            uploadedUrls = imgService.uploadImgList(newFiles, "feed");
            ImgTransactionHelper.deleteOnRollback(imgService, uploadedUrls);
        }

        feed.update(content, nextVintage);

        if (!toRemove.isEmpty()) {
            List<String> removedUrls = toRemove.stream().map(FeedImg::getImgPath).toList();
            feedRepository.deleteImages(toRemove);
            ImgTransactionHelper.deleteAfterCommit(imgService, removedUrls);
        }

        if (!uploadedUrls.isEmpty()) {
            int nextOrder = toKeep.stream().mapToInt(FeedImg::getSortOrder).max().orElse(-1) + 1;
            List<FeedImg> added = new ArrayList<>(uploadedUrls.size());
            for (int i = 0; i < uploadedUrls.size(); i++) {
                added.add(FeedImg.create(feed, uploadedUrls.get(i), nextOrder + i));
            }
            feedRepository.saveImages(added);
        }

        if (nextGenres != null) {
            feedRepository.deleteFeedGenresByFeedId(feedId);
            if (!nextGenres.isEmpty()) {
                List<FeedGenre> fgEntities = nextGenres.stream()
                        .map(g -> FeedGenre.create(feed, g))
                        .toList();
                feedRepository.saveFeedGenres(fgEntities);
            }
        }

        if (!toRemove.isEmpty() || !uploadedUrls.isEmpty() || nextGenres != null) {
            feed.touchUpdatedAt();
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteFeed(Long feedId, Long memberId) {
        Feed feed = feedRepository.findById(feedId)
                .orElseThrow(() -> new EntityNotFoundException("해당 피드를 찾을 수 없습니다."));
        ensureAuthor(feed, memberId);
        performDeleteFeed(feed);
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteFeedByAdmin(Long feedId) {
        Feed feed = feedRepository.findById(feedId)
                .orElseThrow(() -> new EntityNotFoundException("해당 피드를 찾을 수 없습니다."));
        performDeleteFeed(feed);
    }

    @Transactional(rollbackFor = Exception.class)
    public FeedInfo.LikeStatus likeFeed(Long feedId, Long memberId) {
        Feed feed = feedRepository.findById(feedId)
                .orElseThrow(() -> new EntityNotFoundException("해당 피드를 찾을 수 없습니다."));
        Member member = memberRepository.findById(memberId)
                .orElseThrow(MemberException.MemberNotFoundException::new);

        if (!feedRepository.existsLike(feedId, memberId)) {
            try {
                feedRepository.saveLike(FeedLike.create(feed, member));
            } catch (DataIntegrityViolationException ignored) {
                // 동시 중복 좋아요 멱등 처리
            }
        }
        return new FeedInfo.LikeStatus(true, feedRepository.countLikesByFeedId(feedId));
    }

    @Transactional(rollbackFor = Exception.class)
    public FeedInfo.LikeStatus unlikeFeed(Long feedId, Long memberId) {
        if (feedRepository.findById(feedId).isEmpty()) {
            throw new EntityNotFoundException("해당 피드를 찾을 수 없습니다.");
        }
        feedRepository.deleteLike(feedId, memberId);
        return new FeedInfo.LikeStatus(false, feedRepository.countLikesByFeedId(feedId));
    }

    @Transactional(rollbackFor = Exception.class)
    public FeedComment createComment(Long feedId, Long memberId, Long parentCommentId, String content) {
        Feed feed = feedRepository.findById(feedId)
                .orElseThrow(() -> new EntityNotFoundException("해당 피드를 찾을 수 없습니다."));
        Member member = memberRepository.findById(memberId)
                .orElseThrow(MemberException.MemberNotFoundException::new);

        Long authorId = safeMemberId(feed.getMember());
        if (authorId != null && !authorId.equals(memberId) && memberBlockService.isBlockedBy(memberId, authorId)) {
            throw new MemberBlockException.BlockedByAuthorException();
        }

        if (parentCommentId != null && parentCommentId > 0) {
            FeedComment parent = feedRepository.findCommentById(parentCommentId)
                    .orElseThrow(() -> new EntityNotFoundException("부모 댓글을 찾을 수 없습니다."));
            if (!parent.getFeed().getFeedId().equals(feedId)) {
                throw new IllegalArgumentException("잘못된 부모 댓글입니다.");
            }
        }

        return feedRepository.saveComment(FeedComment.create(feed, member, parentCommentId, content));
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateComment(Long feedId, Long commentId, Long memberId, String content) {
        FeedComment comment = feedRepository.findCommentById(commentId)
                .orElseThrow(() -> new EntityNotFoundException("해당 댓글을 찾을 수 없습니다."));
        if (!comment.getFeed().getFeedId().equals(feedId)) {
            throw new EntityNotFoundException("해당 댓글을 찾을 수 없습니다.");
        }
        Long authorId = safeMemberId(comment.getMember());
        if (authorId == null || !authorId.equals(memberId)) {
            throw new AccessDeniedException("댓글 수정 권한이 없습니다.");
        }
        comment.updateContent(content);
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteComment(Long feedId, Long commentId, Long memberId) {
        FeedComment comment = feedRepository.findCommentById(commentId)
                .orElseThrow(() -> new EntityNotFoundException("해당 댓글을 찾을 수 없습니다."));
        if (!comment.getFeed().getFeedId().equals(feedId)) {
            throw new EntityNotFoundException("해당 댓글을 찾을 수 없습니다.");
        }
        Long authorId = safeMemberId(comment.getMember());
        if (authorId == null || !authorId.equals(memberId)) {
            throw new AccessDeniedException("댓글 삭제 권한이 없습니다.");
        }
        feedRepository.deleteComment(comment);
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteCommentByAdmin(Long commentId) {
        FeedComment comment = feedRepository.findCommentById(commentId)
                .orElseThrow(() -> new EntityNotFoundException("해당 댓글을 찾을 수 없습니다."));
        feedRepository.deleteComment(comment);
    }

    private void performDeleteFeed(Feed feed) {
        Long feedId = feed.getFeedId();
        List<String> imgUrls = feedRepository.findImageEntitiesByFeedId(feedId).stream()
                .map(FeedImg::getImgPath)
                .toList();

        feedRepository.deleteAllCommentsByFeedId(feedId);
        feedRepository.deleteAllLikesByFeedId(feedId);
        feedRepository.deleteFeedGenresByFeedId(feedId);
        feedRepository.deleteAllImagesByFeedId(feedId);
        feedRepository.delete(feed);

        if (!imgUrls.isEmpty()) {
            ImgTransactionHelper.deleteAfterCommit(imgService, imgUrls);
        }
    }

    private FeedInfo.SliceResult buildSlice(List<Feed> rows, int pageSize, Long viewerId) {
        boolean hasNext = rows.size() > pageSize;
        List<Feed> pageRows = hasNext ? rows.subList(0, pageSize) : rows;
        if (pageRows.isEmpty()) {
            return new FeedInfo.SliceResult(List.of(), false, null);
        }

        List<Long> feedIds = pageRows.stream().map(Feed::getFeedId).toList();
        Map<Long, List<FeedInfo.Image>> imagesMap = feedRepository.findImagesByFeedIds(feedIds);
        Map<Long, List<GenreInfo.Item>> genresMap = feedRepository.findGenresByFeedIds(feedIds);
        Map<Long, Long> likesCountMap = feedRepository.countLikesByFeedIds(feedIds);
        Map<Long, Long> commentsCountMap = feedRepository.countCommentsByFeedIds(feedIds);
        Set<Long> likedSet = viewerId != null
                ? feedRepository.findLikedFeedIds(viewerId, feedIds)
                : Set.of();

        List<Long> authorIds = pageRows.stream()
                .map(f -> safeMemberId(f.getMember()))
                .filter(id -> id != null && id > 0)
                .distinct()
                .toList();
        Set<Long> followingSet = viewerId != null
                ? memberFollowService.findFollowingIdsIn(viewerId, authorIds)
                : Set.of();

        List<FeedInfo.Summary> summaries = pageRows.stream().map(f -> {
            AuthorMeta author = resolveAuthor(f);
            return new FeedInfo.Summary(
                    f.getFeedId(),
                    author.memberId(),
                    author.nickname(),
                    author.profileImgPath(),
                    followingSet.contains(author.memberId()),
                    f.getContent(),
                    resolveShopTag(f),
                    genresMap.getOrDefault(f.getFeedId(), List.of()),
                    imagesMap.getOrDefault(f.getFeedId(), List.of()),
                    likesCountMap.getOrDefault(f.getFeedId(), 0L),
                    commentsCountMap.getOrDefault(f.getFeedId(), 0L),
                    likedSet.contains(f.getFeedId()),
                    f.getCreatedAt(),
                    f.getUpdatedAt()
            );
        }).toList();

        Long nextLastId = hasNext ? pageRows.get(pageRows.size() - 1).getFeedId() : null;
        return new FeedInfo.SliceResult(summaries, hasNext, nextLastId);
    }

    private Vintage resolveOptionalVintage(Long vintageId) {
        if (vintageId == null || vintageId <= 0) {
            return null;
        }
        return vintageRepository.findBasicInfoById(vintageId)
                .orElseThrow(() -> new IllegalArgumentException("선택한 빈티지 매장을 찾을 수 없습니다."));
    }

    private List<Genre> resolveDistinctGenres(List<Long> genreIds) {
        if (genreIds == null || genreIds.isEmpty()) {
            return List.of();
        }
        Set<Long> uniqueIds = new LinkedHashSet<>();
        for (Long id : genreIds) {
            if (id != null && id > 0) {
                uniqueIds.add(id);
            }
        }
        if (uniqueIds.isEmpty()) {
            return List.of();
        }
        if (uniqueIds.size() > GenreService.MAX_GENRES_PER_SHOP) {
            throw new IllegalArgumentException("장르는 최대 " + GenreService.MAX_GENRES_PER_SHOP + "개까지 선택할 수 있습니다.");
        }
        return genreRepository.findAllByIdsOrdered(uniqueIds).stream()
                .filter(Objects::nonNull)
                .toList();
    }

    private void ensureAuthor(Feed feed, Long memberId) {
        Long authorId = safeMemberId(feed.getMember());
        if (authorId == null || !authorId.equals(memberId)) {
            throw new AccessDeniedException("피드 수정/삭제 권한이 없습니다.");
        }
    }

    private AuthorMeta resolveAuthor(Feed feed) {
        try {
            Member m = feed.getMember();
            if (m != null && m.getMemberId() != null) {
                String nick = (m.getNickname() != null && !m.getNickname().isBlank())
                        ? m.getNickname()
                        : feed.getAuthorNickname();
                return new AuthorMeta(m.getMemberId(), nick, m.getProfileImgPath());
            }
        } catch (EntityNotFoundException ignored) {
            // 탈퇴 회원
        }
        return new AuthorMeta(0L, feed.getAuthorNickname(), null);
    }

    private FeedInfo.ShopTag resolveShopTag(Feed feed) {
        try {
            Vintage v = feed.getVintage();
            if (v != null && v.getVintageId() != null) {
                return new FeedInfo.ShopTag(v.getVintageId(), v.getName(), v.getState(), v.getDistrict());
            }
        } catch (EntityNotFoundException ignored) {
            // 삭제된 매장
        }
        return null;
    }

    private Long safeMemberId(Member member) {
        try {
            return member != null ? member.getMemberId() : null;
        } catch (EntityNotFoundException ignored) {
            return null;
        }
    }

    private int normalizeSize(int size) {
        if (size <= 0) return DEFAULT_PAGE_SIZE;
        return Math.min(size, MAX_PAGE_SIZE);
    }

    private List<MultipartFile> filterNonEmpty(List<MultipartFile> files) {
        if (CollectionUtils.isEmpty(files)) {
            return List.of();
        }
        return files.stream()
                .filter(file -> file != null && !file.isEmpty())
                .toList();
    }

    private record AuthorMeta(Long memberId, String nickname, String profileImgPath) {}
}
