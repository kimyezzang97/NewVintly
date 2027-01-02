package com.vintly.application.feed;

import com.vintly.domain.block.service.MemberBlockService;
import com.vintly.domain.feed.entity.Feed;
import com.vintly.domain.feed.entity.FeedImg;
import com.vintly.domain.feed.repo.FeedRepository;
import com.vintly.domain.follow.service.MemberFollowService;
import com.vintly.domain.genre.entity.Genre;
import com.vintly.domain.genre.repo.GenreRepository;
import com.vintly.domain.img.service.ImgService;
import com.vintly.domain.member.Use;
import com.vintly.domain.member.entity.Member;
import com.vintly.domain.member.repo.MemberRepository;
import com.vintly.domain.vintage.entity.Vintage;
import com.vintly.domain.vintage.repo.VintageRepository;
import com.vintly.interfaces.block.MemberBlockException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class FeedFacadeTest {

    @Mock private FeedRepository feedRepository;
    @Mock private MemberRepository memberRepository;
    @Mock private VintageRepository vintageRepository;
    @Mock private GenreRepository genreRepository;
    @Mock private ImgService imgService;
    @Mock private MemberBlockService memberBlockService;
    @Mock private MemberFollowService memberFollowService;

    @InjectMocks
    private FeedFacade feedFacade;

    @AfterEach
    void tearDown() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    @DisplayName("피드 작성 시 사진(1~5장), 선택 방문 매장, 선택 장르(최대 3개)를 함께 저장한다.")
    void createFeed_savesWithOptionalShopAndGenres() {
        Member member = new Member(7L, "user@test.com", "pw", "빈틀리", null, "ROLE_USER", Use.Y, null, null);
        Vintage shop = Vintage.create("라이저버브", "서울특별시", "마포구", "월드컵로11길 44",
                new BigDecimal("37.55"), new BigDecimal("126.91"), 1L);
        ReflectionTestUtils.setField(shop, "vintageId", 10L);
        Genre g1 = Genre.create("아메카지", 1);
        ReflectionTestUtils.setField(g1, "genreId", 1L);

        MockMultipartFile file = new MockMultipartFile("images", "fit.jpg", "image/jpeg", new byte[]{1, 2, 3});

        given(memberRepository.findById(7L)).willReturn(Optional.of(member));
        given(vintageRepository.findBasicInfoById(10L)).willReturn(Optional.of(shop));
        given(genreRepository.findAllByIdsOrdered(any())).willReturn(List.of(g1));
        given(imgService.uploadImgList(List.of(file), "feed"))
                .willReturn(List.of("https://vintly.co.kr/images/feed/1.jpg"));
        given(feedRepository.save(any(Feed.class))).willAnswer(inv -> {
            Feed saved = inv.getArgument(0);
            ReflectionTestUtils.setField(saved, "feedId", 101L);
            return saved;
        });

        Long feedId = feedFacade.createFeed(7L, "오늘의 착장!", List.of(file), 10L, List.of(1L));

        assertThat(feedId).isEqualTo(101L);
        verify(feedRepository).saveImages(anyList());
        verify(feedRepository).saveFeedGenres(anyList());
    }

    @Test
    @DisplayName("피드 사진이 0장이거나 6장이면 업로드를 수행하지 않고 예외를 던진다.")
    void createFeed_rejectsInvalidImageCount() {
        assertThatThrownBy(() -> feedFacade.createFeed(7L, "내용", List.of(), null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("최소 1장");

        List<MultipartFile> sixFiles = List.of(
                new MockMultipartFile("images", "1.jpg", "image/jpeg", new byte[]{1}),
                new MockMultipartFile("images", "2.jpg", "image/jpeg", new byte[]{1}),
                new MockMultipartFile("images", "3.jpg", "image/jpeg", new byte[]{1}),
                new MockMultipartFile("images", "4.jpg", "image/jpeg", new byte[]{1}),
                new MockMultipartFile("images", "5.jpg", "image/jpeg", new byte[]{1}),
                new MockMultipartFile("images", "6.jpg", "image/jpeg", new byte[]{1})
        );
        assertThatThrownBy(() -> feedFacade.createFeed(7L, "내용", sixFiles, null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("최대 5장");

        verify(imgService, never()).uploadImgList(anyList(), any());
    }

    @Test
    @DisplayName("피드 삭제 시 DB 행을 먼저 삭제하고 물리 이미지 삭제는 트랜잭션 커밋 후 수행한다.")
    void deleteFeed_defersPhysicalFileDeletionUntilAfterCommit() {
        Member member = new Member(7L, "user@test.com", "pw", "빈틀리", null, "ROLE_USER", Use.Y, null, null);
        Feed feed = Feed.create(member, "삭제할 피드", null);
        ReflectionTestUtils.setField(feed, "feedId", 50L);
        FeedImg img = FeedImg.create(feed, "https://vintly.co.kr/images/feed/50.jpg", 0);

        TransactionSynchronizationManager.initSynchronization();
        given(feedRepository.findById(50L)).willReturn(Optional.of(feed));
        given(feedRepository.findImageEntitiesByFeedId(50L)).willReturn(List.of(img));

        feedFacade.deleteFeed(50L, 7L);

        verify(feedRepository).deleteAllCommentsByFeedId(50L);
        verify(feedRepository).deleteAllLikesByFeedId(50L);
        verify(feedRepository).deleteFeedGenresByFeedId(50L);
        verify(feedRepository).deleteAllImagesByFeedId(50L);
        verify(feedRepository).delete(feed);
        verify(imgService, never()).deleteImgList(anyList());

        for (TransactionSynchronization sync : TransactionSynchronizationManager.getSynchronizations()) {
            sync.afterCommit();
        }
        verify(imgService).deleteImgList(List.of("https://vintly.co.kr/images/feed/50.jpg"));
    }

    @Test
    @DisplayName("피드 작성자에게 차단당한 사용자는 댓글을 작성할 수 없다.")
    void createComment_rejectsWhenBlockedByAuthor() {
        Member author = new Member(1L, "a@test.com", "pw", "작성자", null, "ROLE_USER", Use.Y, null, null);
        Member viewer = new Member(2L, "b@test.com", "pw", "방문자", null, "ROLE_USER", Use.Y, null, null);
        Feed feed = Feed.create(author, "피드", null);
        ReflectionTestUtils.setField(feed, "feedId", 10L);

        given(feedRepository.findById(10L)).willReturn(Optional.of(feed));
        given(memberRepository.findById(2L)).willReturn(Optional.of(viewer));
        given(memberBlockService.isBlockedBy(2L, 1L)).willReturn(true);

        assertThatThrownBy(() -> feedFacade.createComment(10L, 2L, 0L, "댓글"))
                .isInstanceOf(MemberBlockException.BlockedByAuthorException.class);
    }

    @Test
    @DisplayName("피드 수정 시 기존 이미지 전체 교체(clearRemainImages)와 장르 전체 해제(clearGenres)를 반영하고 updatedAt을 갱신한다.")
    void updateFeed_replacesAllImagesClearsGenresAndTouchesUpdatedAt() {
        Member author = new Member(7L, "user@test.com", "pw", "빈틀리", null, "ROLE_USER", Use.Y, null, null);
        Feed feed = Feed.create(author, "원래 내용", null);
        ReflectionTestUtils.setField(feed, "feedId", 88L);
        FeedImg oldImg = FeedImg.create(feed, "https://vintly.co.kr/images/feed/old.jpg", 0);
        ReflectionTestUtils.setField(oldImg, "feedImgId", 10L);

        MockMultipartFile newFile = new MockMultipartFile("images", "new.jpg", "image/jpeg", new byte[]{1, 2});

        TransactionSynchronizationManager.initSynchronization();
        given(feedRepository.findById(88L)).willReturn(Optional.of(feed));
        given(feedRepository.findImageEntitiesByFeedId(88L)).willReturn(List.of(oldImg));
        given(imgService.uploadImgList(List.of(newFile), "feed"))
                .willReturn(List.of("https://vintly.co.kr/images/feed/new.jpg"));

        feedFacade.updateFeed(88L, 7L, "원래 내용", null, true, List.of(newFile), null, false, null, true);

        verify(feedRepository).deleteImages(List.of(oldImg));
        verify(feedRepository).saveImages(anyList());
        verify(feedRepository).deleteFeedGenresByFeedId(88L);
        verify(feedRepository, never()).saveFeedGenres(anyList());
        assertThat(feed.getUpdatedAt()).isNotNull();

        for (TransactionSynchronization sync : TransactionSynchronizationManager.getSynchronizations()) {
            sync.afterCommit();
        }
        verify(imgService).deleteImgList(List.of("https://vintly.co.kr/images/feed/old.jpg"));
    }
}
