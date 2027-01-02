package com.vintly.domain.inquiry;

import com.vintly.domain.img.service.ImgService;
import com.vintly.domain.inquiry.dto.InquiryInfo;
import com.vintly.domain.inquiry.entity.Inquiry;
import com.vintly.domain.inquiry.entity.InquiryImg;
import com.vintly.domain.inquiry.repo.InquiryRepository;
import com.vintly.domain.inquiry.service.InquiryService;
import com.vintly.domain.member.Use;
import com.vintly.domain.member.entity.Member;
import com.vintly.domain.member.repo.MemberRepository;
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

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class InquiryServiceTest {

    @Mock private InquiryRepository inquiryRepository;
    @Mock private MemberRepository memberRepository;
    @Mock private ImgService imgService;

    @InjectMocks
    private InquiryService inquiryService;

    @Test
    @DisplayName("이미지 없이 텍스트만으로 1:1 문의를 등록할 수 있다.")
    void create_withoutImages_savesInquiry() {
        Member member = new Member(7L, "user@test.com", "pw", "빈티지러버", "123456", "ROLE_USER", Use.Y, null, null);
        given(memberRepository.findById(7L)).willReturn(Optional.of(member));
        given(inquiryRepository.save(any(Inquiry.class))).willAnswer(inv -> {
            Inquiry saved = inv.getArgument(0);
            ReflectionTestUtils.setField(saved, "inquiryId", 11L);
            return saved;
        });

        Long inquiryId = inquiryService.create(
                7L, InquiryCategory.FEATURE_REQUEST, "  장르 필터 추가 요청  ", "  좋아하는 스타일만 보고 싶어요  ", null
        );

        assertThat(inquiryId).isEqualTo(11L);
        verify(imgService, never()).uploadImgList(any(), any());
        verify(inquiryRepository, never()).saveImages(any());
    }

    @Test
    @DisplayName("첨부 이미지(1~3장)와 함께 문의를 등록하면 업로드 후 순서대로 저장한다.")
    void create_withImages_uploadsAndSavesImages() {
        Member member = new Member(7L, "user@test.com", "pw", "빈티지러버", "123456", "ROLE_USER", Use.Y, null, null);
        MockMultipartFile img1 = new MockMultipartFile("images", "a.jpg", "image/jpeg", new byte[]{1, 2});
        MockMultipartFile img2 = new MockMultipartFile("images", "b.jpg", "image/jpeg", new byte[]{3, 4});

        given(memberRepository.findById(7L)).willReturn(Optional.of(member));
        given(imgService.uploadImgList(List.of(img1, img2), "inquiry"))
                .willReturn(List.of("https://vintly.co.kr/images/inquiry/1.jpg", "https://vintly.co.kr/images/inquiry/2.jpg"));
        given(inquiryRepository.save(any(Inquiry.class))).willAnswer(inv -> {
            Inquiry saved = inv.getArgument(0);
            ReflectionTestUtils.setField(saved, "inquiryId", 12L);
            return saved;
        });

        Long inquiryId = inquiryService.create(
                7L, InquiryCategory.BUG_REPORT, "지도 오류 제보", "마커가 겹쳐 보여요", List.of(img1, img2)
        );

        assertThat(inquiryId).isEqualTo(12L);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<InquiryImg>> captor = ArgumentCaptor.forClass(List.class);
        verify(inquiryRepository).saveImages(captor.capture());
        assertThat(captor.getValue()).hasSize(2);
        assertThat(captor.getValue().get(0).getSortOrder()).isEqualTo(0);
        assertThat(captor.getValue().get(1).getSortOrder()).isEqualTo(1);
    }

    @Test
    @DisplayName("첨부 이미지가 3장을 초과하면 예외를 던지고 업로드를 수행하지 않는다.")
    void create_rejectsMoreThanThreeImages() {
        List<MultipartFile> fourFiles = List.of(
                new MockMultipartFile("images", "1.jpg", "image/jpeg", new byte[]{1}),
                new MockMultipartFile("images", "2.jpg", "image/jpeg", new byte[]{1}),
                new MockMultipartFile("images", "3.jpg", "image/jpeg", new byte[]{1}),
                new MockMultipartFile("images", "4.jpg", "image/jpeg", new byte[]{1})
        );

        assertThatThrownBy(() -> inquiryService.create(
                7L, InquiryCategory.GENERAL, "문의", "내용", fourFiles))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("최대 3장");

        verify(imgService, never()).uploadImgList(any(), any());
    }

    @Test
    @DisplayName("내 문의 내역 조회 시 첨부 이미지와 관리자 답변이 함께 반환된다.")
    void findMyInquiries_returnsImagesAndAdminReply() {
        Member member = new Member(7L, "user@test.com", "pw", "빈티지러버", "123456", "ROLE_USER", Use.Y, null, null);
        Inquiry inq = Inquiry.create(member, InquiryCategory.SHOP_INFO, "주소 수정 요청", "2층으로 이전했어요");
        ReflectionTestUtils.setField(inq, "inquiryId", 20L);
        inq.markInProgress();
        inq.answer("확인 후 매장 주소를 업데이트했습니다.");

        given(inquiryRepository.findByMemberIdOrderByIdDesc(7L)).willReturn(List.of(inq));
        given(inquiryRepository.findImagesByInquiryIds(List.of(20L))).willReturn(Map.of(
                20L, List.of(new InquiryInfo.Image(1L, "https://vintly.co.kr/images/inquiry/1.jpg", 0))
        ));

        List<InquiryInfo.MyItem> result = inquiryService.findMyInquiries(7L);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).status()).isEqualTo(InquiryStatus.ANSWERED);
        assertThat(result.get(0).adminReply()).isEqualTo("확인 후 매장 주소를 업데이트했습니다.");
        assertThat(result.get(0).answeredAt()).isNotNull();
        assertThat(result.get(0).images()).hasSize(1);

        assertThatThrownBy(inq::markInProgress)
                .isInstanceOf(IllegalStateException.class);
    }
}
