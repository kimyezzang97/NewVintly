package com.vintly.interfaces.inquiry;

import com.vintly.domain.inquiry.InquiryCategory;
import com.vintly.domain.inquiry.InquiryStatus;
import com.vintly.domain.inquiry.dto.InquiryInfo;
import com.vintly.domain.inquiry.service.InquiryService;
import com.vintly.domain.member.repo.MemberRepository;
import com.vintly.infra.config.jwt.JWTUtil;
import com.vintly.infra.config.security.SecurityConfig;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.mapping.JpaMetamodelMappingContext;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = InquiryController.class)
@Import({SecurityConfig.class, JWTUtil.class})
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "secret=test-secret-key-for-inquiry-controller-tests-32-bytes",
        "cors.allowed-origins=https://vintly.co.kr,http://localhost:3000"
})
class InquiryControllerTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JWTUtil jwtUtil;

    @MockitoBean private JpaMetamodelMappingContext jpaMetamodelMappingContext;
    @MockitoBean private MemberRepository memberRepository;
    @MockitoBean private StringRedisTemplate stringRedisTemplate;
    @MockitoBean private InquiryService inquiryService;

    @Test
    @DisplayName("비로그인 상태에서 문의 등록 및 내 문의 조회 API 호출 시 401을 반환한다.")
    void unauthenticated_returns401() throws Exception {
        mockMvc.perform(multipart("/api/v1/inquiries")
                        .param("category", "FEATURE_REQUEST")
                        .param("title", "기능 제안")
                        .param("content", "내용"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/inquiries/me"))
                .andExpect(status().isUnauthorized());

        verify(inquiryService, never()).create(anyLong(), any(), anyString(), anyString(), any());
    }

    @Test
    @DisplayName("로그인 사용자가 문의와 선택 이미지를 전송하면 200과 inquiryId를 반환한다.")
    void createInquiry_authenticated_returns200() throws Exception {
        String token = jwtUtil.createJwt("access", "user@vintly.co.kr", "ROLE_USER", 7L, 60_000L);
        MockMultipartFile img = new MockMultipartFile("images", "capture.png", "image/png", new byte[]{1, 2, 3});

        given(inquiryService.create(eq(7L), eq(InquiryCategory.BUG_REPORT), eq("화면 오류"), eq("상세 설명"), anyList()))
                .willReturn(44L);

        mockMvc.perform(multipart("/api/v1/inquiries")
                        .file(img)
                        .header("access", token)
                        .param("category", "BUG_REPORT")
                        .param("title", "화면 오류")
                        .param("content", "상세 설명"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.inquiryId").value(44));
    }

    @Test
    @DisplayName("제목 누락 또는 이미지 4장 첨부 시 검증 실패(code=400)를 반환한다.")
    void createInquiry_validationErrors_return400() throws Exception {
        String token = jwtUtil.createJwt("access", "user@vintly.co.kr", "ROLE_USER", 7L, 60_000L);

        mockMvc.perform(multipart("/api/v1/inquiries")
                        .header("access", token)
                        .param("category", "GENERAL")
                        .param("title", "")
                        .param("content", "내용"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value(400));

        mockMvc.perform(multipart("/api/v1/inquiries")
                        .file(new MockMultipartFile("images", "1.jpg", "image/jpeg", new byte[]{1}))
                        .file(new MockMultipartFile("images", "2.jpg", "image/jpeg", new byte[]{1}))
                        .file(new MockMultipartFile("images", "3.jpg", "image/jpeg", new byte[]{1}))
                        .file(new MockMultipartFile("images", "4.jpg", "image/jpeg", new byte[]{1}))
                        .header("access", token)
                        .param("category", "GENERAL")
                        .param("title", "문의")
                        .param("content", "내용"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value(400));

        verify(inquiryService, never()).create(anyLong(), any(), anyString(), anyString(), any());
    }

    @Test
    @DisplayName("로그인 사용자가 GET /api/v1/inquiries/me 호출 시 본인 문의 내역과 답변을 반환한다.")
    void getMyInquiries_authenticated_returnsList() throws Exception {
        String token = jwtUtil.createJwt("access", "user@vintly.co.kr", "ROLE_USER", 7L, 60_000L);
        LocalDateTime now = LocalDateTime.of(2027, 1, 1, 15, 0);

        given(inquiryService.findMyInquiries(7L)).willReturn(List.of(
                new InquiryInfo.MyItem(
                        44L,
                        InquiryCategory.FEATURE_REQUEST,
                        "다크모드 요청",
                        "다크모드 지원 부탁드려요",
                        InquiryStatus.ANSWERED,
                        "좋은 의견 감사합니다! 검토하겠습니다.",
                        now,
                        now.minusHours(1),
                        List.of(new InquiryInfo.Image(1L, "https://vintly.co.kr/images/inquiry/1.jpg", 0))
                )
        ));

        mockMvc.perform(get("/api/v1/inquiries/me").header("access", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].inquiryId").value(44))
                .andExpect(jsonPath("$.data[0].status").value("ANSWERED"))
                .andExpect(jsonPath("$.data[0].adminReply").value("좋은 의견 감사합니다! 검토하겠습니다."))
                .andExpect(jsonPath("$.data[0].images[0].imgPath").value("https://vintly.co.kr/images/inquiry/1.jpg"));
    }
}
