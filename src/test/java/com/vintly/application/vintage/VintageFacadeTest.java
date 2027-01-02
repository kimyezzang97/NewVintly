package com.vintly.application.vintage;

import com.vintly.domain.block.service.MemberBlockService;
import com.vintly.domain.genre.dto.GenreInfo;
import com.vintly.domain.genre.service.GenreService;
import com.vintly.domain.img.service.ImgService;
import com.vintly.domain.member.service.MemberService;
import com.vintly.domain.vintage.entity.Vintage;
import com.vintly.domain.vintage.service.VintageService;
import com.vintly.domain.vintagecomment.service.VintageCommentService;
import com.vintly.domain.vintageimg.entity.VintageImg;
import com.vintly.domain.vintageimg.service.VintageImgService;
import com.vintly.domain.vintagelike.service.VintageLikeService;
import com.vintly.interfaces.vintage.VintageRequest;
import com.vintly.interfaces.vintage.VintageResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class VintageFacadeTest {

    @Mock private ImgService imgService;
    @Mock private VintageLikeService vintageLikeService;
    @Mock private VintageImgService vintageImgService;
    @Mock private VintageCommentService vintageCommentService;
    @Mock private VintageService vintageService;
    @Mock private GenreService genreService;
    @Mock private MemberService memberService;
    @Mock private MemberBlockService memberBlockService;

    @InjectMocks
    private VintageFacade vintageFacade;

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    @DisplayName("비로그인 사용자도 빈티지 매장 상세를 조회할 수 있고 liked=false로 반환된다.")
    void getVintage_allowsAnonymousUser() {
        // Arrange
        SecurityContextHolder.clearContext();
        Vintage vintage = vintage(1L, 100L);
        given(vintageService.findBasicInfoById(1L)).willReturn(Optional.of(vintage));
        given(vintageImgService.findImgListByVintageId(1L)).willReturn(List.of());
        given(vintageLikeService.countLikesByVintageId(1L)).willReturn(5);
        given(vintageCommentService.findCommentsByVintageId(1L, List.of())).willReturn(List.of());
        given(genreService.findGenresByVintageId(1L)).willReturn(List.of(new GenreInfo.Item(1L, "아메카지", 1)));

        // Act
        VintageResponse.Vintage response = vintageFacade.getVintage(1L);

        // Assert
        assertThat(response.vintageId()).isEqualTo(1L);
        assertThat(response.name()).isEqualTo("기존 매장");
        assertThat(response.instagram()).isNull();
        assertThat(response.genres()).hasSize(1);
        assertThat(response.genres().get(0).name()).isEqualTo("아메카지");
        assertThat(response.likeCount()).isEqualTo(5);
        assertThat(response.liked()).isFalse();
        verify(memberService, never()).findByEmail(any());
        verify(memberBlockService, never()).findBlockedIds(any());
    }

    @Test
    @DisplayName("빈티지 매장 상세 조회 시 등록된 인스타그램 정보가 함께 반환된다.")
    void getVintage_returnsInstagramWhenPresent() {
        // Arrange
        SecurityContextHolder.clearContext();
        Vintage vintage = Vintage.create(
                "밀리언아카이브", "서울", "성동구", "성수이로 152 2층",
                new BigDecimal("37.544500"), new BigDecimal("127.056000"),
                100L, "  @millionarchive  "
        );
        ReflectionTestUtils.setField(vintage, "vintageId", 1L);
        given(vintageService.findBasicInfoById(1L)).willReturn(Optional.of(vintage));
        given(vintageImgService.findImgListByVintageId(1L)).willReturn(List.of());
        given(vintageLikeService.countLikesByVintageId(1L)).willReturn(0);
        given(vintageCommentService.findCommentsByVintageId(1L, List.of())).willReturn(List.of());

        // Act
        VintageResponse.Vintage response = vintageFacade.getVintage(1L);

        // Assert
        assertThat(response.instagram()).isEqualTo("@millionarchive");
    }

    @Test
    @DisplayName("deleteVintage와 deleteAllCommentsByVintage에는 @Transactional(rollbackFor = Exception.class)이 선언되어야 한다.")
    void deleteVintage_hasTransactionalRollbackForException() throws NoSuchMethodException {
        // Arrange & Act
        Method deleteVintage = VintageFacade.class.getMethod("deleteVintage", Long.class);
        Transactional facadeTx = deleteVintage.getAnnotation(Transactional.class);

        Method deleteComments = VintageCommentService.class.getMethod("deleteAllCommentsByVintage", Vintage.class);
        Transactional commentTx = deleteComments.getAnnotation(Transactional.class);

        // Assert
        assertThat(facadeTx).isNotNull();
        assertThat(facadeTx.rollbackFor()).contains(Exception.class);
        assertThat(commentTx).isNotNull();
        assertThat(commentTx.rollbackFor()).contains(Exception.class);
    }

    @Test
    @DisplayName("빈티지 매장 삭제 시 DB 삭제를 먼저 수행하고 물리 파일은 트랜잭션 커밋 후에만 삭제한다.")
    void deleteVintage_deletesDbRowsFirstAndDefersFileDeletionUntilCommit() {
        // Arrange
        Vintage vintage = vintage(1L, 100L);
        VintageImg img1 = vintageImg(100L, vintage, "https://vintly.co.kr/images/vintage/1.jpg");
        VintageImg img2 = vintageImg(200L, vintage, "https://vintly.co.kr/images/vintage/2.jpg");

        TransactionSynchronizationManager.initSynchronization();
        given(vintageService.findBasicInfoById(1L)).willReturn(Optional.of(vintage));
        given(vintageImgService.findImgEntityListByVintage(vintage)).willReturn(List.of(img1, img2));

        // Act
        vintageFacade.deleteVintage(1L);

        // Assert — 커밋 전 물리 파일 미삭제
        verify(genreService).deleteAllByVintageId(1L);
        verify(vintageCommentService).deleteAllCommentsByVintage(vintage);
        verify(vintageLikeService).deleteAllLikesByVintage(vintage);
        verify(vintageImgService).deleteAll(List.of(img1, img2));
        verify(vintageService).delete(vintage);
        verify(imgService, never()).deleteImgList(anyList());

        // 커밋 후 물리 파일 삭제
        triggerAfterCommit();
        verify(imgService).deleteImgList(List.of(
                "https://vintly.co.kr/images/vintage/1.jpg",
                "https://vintly.co.kr/images/vintage/2.jpg"
        ));
    }

    @Test
    @DisplayName("빈티지 매장 삭제 중 DB 오류로 롤백되면 물리 파일은 보존된다.")
    void deleteVintage_preservesFilesOnRollback() {
        // Arrange
        Vintage vintage = vintage(1L, 100L);
        VintageImg img1 = vintageImg(100L, vintage, "https://vintly.co.kr/images/vintage/1.jpg");

        TransactionSynchronizationManager.initSynchronization();
        given(vintageService.findBasicInfoById(1L)).willReturn(Optional.of(vintage));
        given(vintageImgService.findImgEntityListByVintage(vintage)).willReturn(List.of(img1));
        willThrow(new RuntimeException("DB fail")).given(vintageService).delete(vintage);

        // Act & Assert
        assertThatThrownBy(() -> vintageFacade.deleteVintage(1L))
                .isInstanceOf(RuntimeException.class);
        triggerAfterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK);

        verify(imgService, never()).deleteImgList(anyList());
    }

    @Test
    @DisplayName("빈티지 부분 수정 시 imgList가 null이어도 NPE 없이 통과하고 null 필드는 기존 값을 덮어쓰지 않는다.")
    void updateVintage_partialPatchWithNullImgList_preservesExistingValues() {
        // Arrange
        Vintage vintage = vintage(1L, 100L);
        VintageImg img1 = vintageImg(100L, vintage, "https://vintly.co.kr/images/vintage/1.jpg");

        TransactionSynchronizationManager.initSynchronization();
        given(vintageService.findBasicInfoById(1L)).willReturn(Optional.of(vintage));
        given(vintageImgService.findImgEntityListByVintage(vintage)).willReturn(List.of(img1));

        VintageRequest.UpdateVintage request = new VintageRequest.UpdateVintage(
                "새 매장명", null, null, null, null, null, List.of(100L), null);

        // Act
        vintageFacade.updateVintage(1L, request);
        triggerAfterCommit();

        // Assert
        assertThat(vintage.getName()).isEqualTo("새 매장명");
        assertThat(vintage.getState()).isEqualTo("서울특별시");
        assertThat(vintage.getDistrict()).isEqualTo("마포구");
        assertThat(vintage.getDetailAddr()).isEqualTo("연남동 1-1");
        assertThat(vintage.getLat()).isEqualByComparingTo("37.566500");
        assertThat(vintage.getLon()).isEqualByComparingTo("126.978000");
        assertThat(vintage.getVintageImageId()).isEqualTo(100L);
        verify(imgService, never()).uploadImgList(any(), any());
        verify(imgService, never()).deleteImgList(anyList());
    }

    @Test
    @DisplayName("빈티지 수정 시 instagram이 null이면 기존 값을 유지하고, 값이 있으면 수정, 빈 문자열이면 null로 초기화한다.")
    void updateVintage_updatesAndClearsInstagram() {
        // Arrange
        Vintage vintage = Vintage.create(
                "기존 매장", "서울특별시", "마포구", "연남동 1-1",
                new BigDecimal("37.566500"), new BigDecimal("126.978000"),
                100L, "@old_insta"
        );
        ReflectionTestUtils.setField(vintage, "vintageId", 1L);
        VintageImg img1 = vintageImg(100L, vintage, "https://vintly.co.kr/images/vintage/1.jpg");

        TransactionSynchronizationManager.initSynchronization();
        given(vintageService.findBasicInfoById(1L)).willReturn(Optional.of(vintage));
        given(vintageImgService.findImgEntityListByVintage(vintage)).willReturn(List.of(img1));

        // 1) null 전달 -> 기존 값 유지
        vintageFacade.updateVintage(1L, new VintageRequest.UpdateVintage(
                null, null, null, null, null, null, List.of(100L), null, null, null));
        assertThat(vintage.getInstagram()).isEqualTo("@old_insta");

        // 2) 새 값 전달 -> trim 후 반영
        vintageFacade.updateVintage(1L, new VintageRequest.UpdateVintage(
                null, null, null, null, null, null, List.of(100L), null, null, "  @new_insta  "));
        assertThat(vintage.getInstagram()).isEqualTo("@new_insta");

        // 3) 빈 문자열 전달 -> 미등록(null)으로 초기화
        vintageFacade.updateVintage(1L, new VintageRequest.UpdateVintage(
                null, null, null, null, null, null, List.of(100L), null, null, "   ", List.of(1L, 3L)));
        assertThat(vintage.getInstagram()).isNull();
        verify(genreService).replaceVintageGenres(vintage, List.of(1L, 3L));

        triggerAfterCommit();
    }

    @Test
    @DisplayName("빈티지 수정 시 기존 대표 이미지가 삭제되면 남은 첫 번째 이미지가 대표 이미지로 자동 승격된다.")
    void updateVintage_promotesFirstRemainingImageWhenThumbnailDeleted() {
        // Arrange
        Vintage vintage = vintage(1L, 100L);
        VintageImg img1 = vintageImg(100L, vintage, "https://vintly.co.kr/images/vintage/1.jpg");
        VintageImg img2 = vintageImg(200L, vintage, "https://vintly.co.kr/images/vintage/2.jpg");

        TransactionSynchronizationManager.initSynchronization();
        given(vintageService.findBasicInfoById(1L)).willReturn(Optional.of(vintage));
        given(vintageImgService.findImgEntityListByVintage(vintage)).willReturn(List.of(img1, img2));

        VintageRequest.UpdateVintage request = new VintageRequest.UpdateVintage(
                null, null, null, null, null, null, List.of(200L), null);

        // Act
        vintageFacade.updateVintage(1L, request);

        // Assert
        assertThat(vintage.getVintageImageId()).isEqualTo(200L);
        verify(vintageImgService).deleteAll(List.of(img1));
        verify(imgService, never()).deleteImgList(anyList());

        triggerAfterCommit();
        verify(imgService).deleteImgList(List.of("https://vintly.co.kr/images/vintage/1.jpg"));
    }

    @Test
    @DisplayName("빈티지 수정 시 기존 대표 이미지를 유지하면서 새 이미지를 추가하면 기존 대표 이미지를 유지한다.")
    void updateVintage_keepsExistingThumbnailWhenNotDeleted() {
        // Arrange
        Vintage vintage = vintage(1L, 100L);
        VintageImg img1 = vintageImg(100L, vintage, "https://vintly.co.kr/images/vintage/1.jpg");
        VintageImg newImg = vintageImg(300L, vintage, "https://vintly.co.kr/images/vintage/new.jpg");
        MockMultipartFile newFile = new MockMultipartFile("imgList", "new.jpg", "image/jpeg", new byte[]{1, 2, 3});

        TransactionSynchronizationManager.initSynchronization();
        given(vintageService.findBasicInfoById(1L)).willReturn(Optional.of(vintage));
        given(vintageImgService.findImgEntityListByVintage(vintage)).willReturn(List.of(img1));
        given(imgService.uploadImgList(List.of(newFile), "vintage"))
                .willReturn(List.of("https://vintly.co.kr/images/vintage/new.jpg"));
        given(vintageImgService.saveImgList(List.of("https://vintly.co.kr/images/vintage/new.jpg"), vintage))
                .willReturn(List.of(newImg));

        VintageRequest.UpdateVintage request = new VintageRequest.UpdateVintage(
                null, null, null, null, null, null, List.of(100L), List.of(newFile));

        // Act
        vintageFacade.updateVintage(1L, request);
        triggerAfterCommit();

        // Assert
        assertThat(vintage.getVintageImageId()).isEqualTo(100L);
    }

    @Test
    @DisplayName("빈티지 수정 시 기존 이미지를 모두 삭제하고 새 이미지를 올리면 새 첫 이미지가 대표 이미지가 된다.")
    void updateVintage_promotesFirstNewImageWhenAllExistingDeleted() {
        // Arrange
        Vintage vintage = vintage(1L, 100L);
        VintageImg img1 = vintageImg(100L, vintage, "https://vintly.co.kr/images/vintage/1.jpg");
        VintageImg newImg = vintageImg(300L, vintage, "https://vintly.co.kr/images/vintage/new.jpg");
        MockMultipartFile newFile = new MockMultipartFile("imgList", "new.jpg", "image/jpeg", new byte[]{1, 2, 3});

        TransactionSynchronizationManager.initSynchronization();
        given(vintageService.findBasicInfoById(1L)).willReturn(Optional.of(vintage));
        given(vintageImgService.findImgEntityListByVintage(vintage)).willReturn(List.of(img1));
        given(imgService.uploadImgList(List.of(newFile), "vintage"))
                .willReturn(List.of("https://vintly.co.kr/images/vintage/new.jpg"));
        given(vintageImgService.saveImgList(List.of("https://vintly.co.kr/images/vintage/new.jpg"), vintage))
                .willReturn(List.of(newImg));

        VintageRequest.UpdateVintage request = new VintageRequest.UpdateVintage(
                null, null, null, null, null, null, List.of(), List.of(newFile));

        // Act
        vintageFacade.updateVintage(1L, request);
        triggerAfterCommit();

        // Assert
        assertThat(vintage.getVintageImageId()).isEqualTo(300L);
    }

    @Test
    @DisplayName("빈티지 수정 시 유지 이미지와 신규 이미지가 모두 0장이면 예외를 던지고 DB/파일을 건드리지 않는다.")
    void updateVintage_rejectsWhenNoImagesRemain() {
        // Arrange
        Vintage vintage = vintage(1L, 100L);
        VintageImg img1 = vintageImg(100L, vintage, "https://vintly.co.kr/images/vintage/1.jpg");

        given(vintageService.findBasicInfoById(1L)).willReturn(Optional.of(vintage));
        given(vintageImgService.findImgEntityListByVintage(vintage)).willReturn(List.of(img1));

        VintageRequest.UpdateVintage request = new VintageRequest.UpdateVintage(
                null, null, null, null, null, null, List.of(), null);

        // Act & Assert
        assertThatThrownBy(() -> vintageFacade.updateVintage(1L, request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("최소 1장");

        verify(vintageImgService, never()).deleteAll(anyList());
        verify(imgService, never()).deleteImgList(anyList());
    }

    @Test
    @DisplayName("빈티지 수정 시 유지되는 이미지 중 원하는 ID를 대표 이미지로 직접 지정할 수 있다.")
    void updateVintage_allowsExplicitThumbnailSelection() {
        // Arrange
        Vintage vintage = vintage(1L, 100L);
        VintageImg img1 = vintageImg(100L, vintage, "https://vintly.co.kr/images/vintage/1.jpg");
        VintageImg img2 = vintageImg(200L, vintage, "https://vintly.co.kr/images/vintage/2.jpg");

        TransactionSynchronizationManager.initSynchronization();
        given(vintageService.findBasicInfoById(1L)).willReturn(Optional.of(vintage));
        given(vintageImgService.findImgEntityListByVintage(vintage)).willReturn(List.of(img1, img2));

        VintageRequest.UpdateVintage request = new VintageRequest.UpdateVintage(
                null, null, null, null, null, null, List.of(100L, 200L), null, 200L);

        // Act
        vintageFacade.updateVintage(1L, request);
        triggerAfterCommit();

        // Assert
        assertThat(vintage.getVintageImageId()).isEqualTo(200L);
    }

    @Test
    @DisplayName("빈티지 수정 시 유지 + 신규 이미지 합계가 10장을 넘으면 예외를 던지고 DB/파일을 건드리지 않는다.")
    void updateVintage_rejectsWhenTotalImagesExceedTen() {
        // Arrange
        Vintage vintage = vintage(1L, 101L);
        List<VintageImg> existing = new ArrayList<>();
        List<Long> remainIds = new ArrayList<>();
        for (int i = 1; i <= 8; i++) {
            existing.add(vintageImg(100L + i, vintage, "https://vintly.co.kr/images/vintage/" + i + ".jpg"));
            remainIds.add(100L + i);
        }
        List<MultipartFile> newFiles = List.of(
                new MockMultipartFile("imgList", "n1.jpg", "image/jpeg", new byte[]{1}),
                new MockMultipartFile("imgList", "n2.jpg", "image/jpeg", new byte[]{1}),
                new MockMultipartFile("imgList", "n3.jpg", "image/jpeg", new byte[]{1})
        );

        given(vintageService.findBasicInfoById(1L)).willReturn(Optional.of(vintage));
        given(vintageImgService.findImgEntityListByVintage(vintage)).willReturn(existing);

        VintageRequest.UpdateVintage request = new VintageRequest.UpdateVintage(
                null, null, null, null, null, null, remainIds, newFiles);

        // Act & Assert
        assertThatThrownBy(() -> vintageFacade.updateVintage(1L, request))
                .isInstanceOf(IllegalArgumentException.class);

        verify(vintageImgService, never()).deleteAll(anyList());
        verify(imgService, never()).uploadImgList(anyList(), any());
    }

    @Test
    @DisplayName("빈티지 수정 중 DB 저장이 실패해 롤백되면 새로 업로드된 파일만 정리되고 기존 파일은 유지된다.")
    void updateVintage_cleansUpNewUploadsAndPreservesOldFilesOnRollback() {
        // Arrange
        Vintage vintage = vintage(1L, 100L);
        VintageImg img1 = vintageImg(100L, vintage, "https://vintly.co.kr/images/vintage/old.jpg");
        MockMultipartFile newFile = new MockMultipartFile("imgList", "new.jpg", "image/jpeg", new byte[]{1, 2, 3});
        List<String> uploaded = List.of("https://vintly.co.kr/images/vintage/new.jpg");

        TransactionSynchronizationManager.initSynchronization();
        given(vintageService.findBasicInfoById(1L)).willReturn(Optional.of(vintage));
        given(vintageImgService.findImgEntityListByVintage(vintage)).willReturn(List.of(img1));
        given(imgService.uploadImgList(List.of(newFile), "vintage")).willReturn(uploaded);
        willThrow(new RuntimeException("DB fail")).given(vintageImgService).saveImgList(uploaded, vintage);

        VintageRequest.UpdateVintage request = new VintageRequest.UpdateVintage(
                null, null, null, null, null, null, List.of(), List.of(newFile));

        // Act & Assert
        assertThatThrownBy(() -> vintageFacade.updateVintage(1L, request))
                .isInstanceOf(RuntimeException.class);
        triggerAfterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<String>> captor = ArgumentCaptor.forClass(List.class);
        verify(imgService).deleteImgList(captor.capture());
        assertThat(captor.getValue()).containsExactly("https://vintly.co.kr/images/vintage/new.jpg");
    }

    // --- helpers ---

    private Vintage vintage(Long id, Long thumbnailId) {
        Vintage vintage = Vintage.create(
                "기존 매장",
                "서울특별시",
                "마포구",
                "연남동 1-1",
                new BigDecimal("37.566500"),
                new BigDecimal("126.978000"),
                thumbnailId
        );
        ReflectionTestUtils.setField(vintage, "vintageId", id);
        return vintage;
    }

    private VintageImg vintageImg(Long id, Vintage vintage, String path) {
        VintageImg img = VintageImg.create(vintage, path);
        ReflectionTestUtils.setField(img, "vintageImgId", id);
        return img;
    }

    private void triggerAfterCommit() {
        for (TransactionSynchronization sync : TransactionSynchronizationManager.getSynchronizations()) {
            sync.afterCommit();
        }
        triggerAfterCompletion(TransactionSynchronization.STATUS_COMMITTED);
    }

    private void triggerAfterCompletion(int status) {
        for (TransactionSynchronization sync : TransactionSynchronizationManager.getSynchronizations()) {
            sync.afterCompletion(status);
        }
    }
}
