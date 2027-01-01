package com.vintly.domain.vintagerequest;

import com.vintly.domain.genre.service.GenreService;
import com.vintly.domain.img.service.ImgService;
import com.vintly.domain.member.Use;
import com.vintly.domain.member.entity.Member;
import com.vintly.domain.member.repo.MemberRepository;
import com.vintly.domain.vintagerequest.entity.VintageRegisterRequest;
import com.vintly.domain.vintagerequest.entity.VintageRegisterRequestImg;
import com.vintly.domain.vintagerequest.repo.VintageRegisterRequestRepository;
import com.vintly.domain.vintagerequest.service.VintageRegisterRequestService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class VintageRegisterRequestServiceTest {

    @Mock private VintageRegisterRequestRepository requestRepository;
    @Mock private MemberRepository memberRepository;
    @Mock private ImgService imgService;
    @Mock private GenreService genreService;

    @InjectMocks
    private VintageRegisterRequestService requestService;

    @Test
    @DisplayName("매장 사진(1~10장)과 선택 대표 소유 확인 사진 1장을 업로드해 저장한다.")
    void create_uploadsShopAndOwnershipProofImages() {
        // Arrange
        Member member = new Member(7L, "user@test.com", "pw", "빈티지러버", "123456", "ROLE_USER", Use.Y, null, null);
        MockMultipartFile shopImg1 = new MockMultipartFile("images", "shop1.jpg", "image/jpeg", new byte[]{1, 2});
        MockMultipartFile shopImg2 = new MockMultipartFile("images", "shop2.jpg", "image/jpeg", new byte[]{3, 4});
        MockMultipartFile proofImg = new MockMultipartFile("ownershipProofImage", "proof.jpg", "image/jpeg", new byte[]{5, 6});

        given(memberRepository.findById(7L)).willReturn(Optional.of(member));
        given(imgService.uploadImgList(List.of(shopImg1, shopImg2), "vintage-request"))
                .willReturn(List.of("https://vintly.co.kr/images/vintage-request/1.jpg", "https://vintly.co.kr/images/vintage-request/2.jpg"));
        given(imgService.uploadImgList(List.of(proofImg), "vintage-request-proof"))
                .willReturn(List.of("https://vintly.co.kr/images/vintage-request-proof/p.jpg"));
        given(requestRepository.save(any(VintageRegisterRequest.class))).willAnswer(inv -> {
            VintageRegisterRequest saved = inv.getArgument(0);
            ReflectionTestUtils.setField(saved, "requestId", 99L);
            return saved;
        });

        // Act
        Long requestId = requestService.create(
                7L, "라이저버브", "서울 마포구 월드컵로11길 44 1층", "@riseabove_kr",
                "홍길동", "010-1234-5678", true, List.of(shopImg1, shopImg2), proofImg, List.of(1L, 5L)
        );

        // Assert
        assertThat(requestId).isEqualTo(99L);

        ArgumentCaptor<VintageRegisterRequest> reqCaptor = ArgumentCaptor.forClass(VintageRegisterRequest.class);
        verify(requestRepository).save(reqCaptor.capture());
        assertThat(reqCaptor.getValue().getOwnershipProofImgPath())
                .isEqualTo("https://vintly.co.kr/images/vintage-request-proof/p.jpg");
        verify(genreService).saveRequestGenres(any(VintageRegisterRequest.class), eq(List.of(1L, 5L)));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<VintageRegisterRequestImg>> imgsCaptor = ArgumentCaptor.forClass(List.class);
        verify(requestRepository).saveImages(imgsCaptor.capture());
        assertThat(imgsCaptor.getValue()).hasSize(2);
        assertThat(imgsCaptor.getValue().get(0).getSortOrder()).isEqualTo(0);
        assertThat(imgsCaptor.getValue().get(1).getSortOrder()).isEqualTo(1);
    }

    @Test
    @DisplayName("대표 소유 확인 사진 없이 매장 사진만으로도 요청을 정상 접수할 수 있다.")
    void create_allowsMissingOwnershipProofImage() {
        // Arrange
        Member member = new Member(7L, "user@test.com", "pw", "빈티지러버", "123456", "ROLE_USER", Use.Y, null, null);
        MockMultipartFile shopImg = new MockMultipartFile("images", "shop1.jpg", "image/jpeg", new byte[]{1, 2});

        given(memberRepository.findById(7L)).willReturn(Optional.of(member));
        given(imgService.uploadImgList(List.of(shopImg), "vintage-request"))
                .willReturn(List.of("https://vintly.co.kr/images/vintage-request/1.jpg"));
        given(requestRepository.save(any(VintageRegisterRequest.class))).willAnswer(inv -> {
            VintageRegisterRequest saved = inv.getArgument(0);
            ReflectionTestUtils.setField(saved, "requestId", 100L);
            return saved;
        });

        // Act
        Long requestId = requestService.create(
                7L, "라이저버브", "서울 마포구", null, "홍길동", "010-1234-5678", true, List.of(shopImg), null
        );

        // Assert
        assertThat(requestId).isEqualTo(100L);
        verify(imgService, never()).uploadImgList(any(), eq("vintage-request-proof"));
    }

    @Test
    @DisplayName("매장 사진이 0장이거나 10장을 초과하면 예외를 던지고 업로드를 수행하지 않는다.")
    void create_rejectsEmptyOrOverTenShopImages() {
        assertThatThrownBy(() -> requestService.create(
                7L, "라이저버브", "서울 마포구", null, "홍길동", "010-1234-5678", true, List.of(), null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("최소 1장");

        List<MultipartFile> eleven = new ArrayList<>();
        for (int i = 0; i < 11; i++) {
            eleven.add(new MockMultipartFile("images", "s" + i + ".jpg", "image/jpeg", new byte[]{1}));
        }
        assertThatThrownBy(() -> requestService.create(
                7L, "라이저버브", "서울 마포구", null, "홍길동", "010-1234-5678", true, eleven, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("최대 10장");

        verify(imgService, never()).uploadImgList(any(), any());
    }
}
