package com.vintly.interfaces.admin;

import com.vintly.application.admin.AdminInquiryFacade;
import com.vintly.domain.inquiry.InquiryCategory;
import com.vintly.domain.inquiry.InquiryStatus;
import com.vintly.domain.inquiry.dto.InquiryInfo;
import com.vintly.domain.member.repo.MemberRepository;
import com.vintly.infra.config.jwt.JWTUtil;
import com.vintly.infra.config.security.SecurityConfig;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.mapping.JpaMetamodelMappingContext;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = AdminInquiryController.class)
@Import({SecurityConfig.class, JWTUtil.class, AdminControllerAdvice.class})
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "secret=test-secret-key-for-admin-inquiry-controller-tests-32-bytes",
        "cors.allowed-origins=https://vintly.co.kr"
})
class AdminInquiryControllerTest {

    @Autowired private MockMvc mockMvc;

    @MockitoBean private JpaMetamodelMappingContext jpaMetamodelMappingContext;
    @MockitoBean private MemberRepository memberRepository;
    @MockitoBean private StringRedisTemplate stringRedisTemplate;
    @MockitoBean private AdminInquiryFacade inquiryFacade;

    @Test
    @DisplayName("문의 목록 화면은 상태별 카운트, 유형, 제목, 작성자를 렌더링한다.")
    @WithMockUser(username = "admin@vintly.co.kr", roles = "ADMIN")
    void listPage_rendersInquiriesAndCounts() throws Exception {
        InquiryInfo.AdminSummary item = sampleSummary(10L, InquiryStatus.PENDING);
        given(inquiryFacade.getInquiryPage(eq(InquiryStatus.PENDING), eq(InquiryCategory.FEATURE_REQUEST), eq("필터"), eq(PageRequest.of(0, 15))))
                .willReturn(new PageImpl<>(List.of(item), PageRequest.of(0, 15), 1));
        given(inquiryFacade.getStatusCounts())
                .willReturn(new AdminInquiryFacade.StatusCounts(4, 2, 1, 1));

        mockMvc.perform(get("/admin/inquiries")
                        .param("status", "PENDING")
                        .param("category", "FEATURE_REQUEST")
                        .param("keyword", "필터"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/html"))
                .andExpect(content().string(containsString("필터 기능 요청")))
                .andExpect(content().string(containsString("신청자닉")))
                .andExpect(content().string(containsString("/admin/inquiries/10")));
    }

    @Test
    @DisplayName("문의 상세 화면은 본문, 첨부 이미지, 답변 입력 폼을 렌더링한다.")
    @WithMockUser(username = "admin@vintly.co.kr", roles = "ADMIN")
    void detailPage_rendersDetailsAndImages() throws Exception {
        given(inquiryFacade.getInquiryDetail(10L))
                .willReturn(new AdminInquiryFacade.AdminInquiryDetail(
                        sampleSummary(10L, InquiryStatus.PENDING),
                        List.of(new InquiryInfo.Image(1L, "https://vintly.co.kr/images/inquiry/1.jpg", 0))
                ));

        mockMvc.perform(get("/admin/inquiries/10"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("필터 기능 요청")))
                .andExpect(content().string(containsString("https://vintly.co.kr/images/inquiry/1.jpg")))
                .andExpect(content().string(containsString("답변 등록")));
    }

    @Test
    @DisplayName("존재하지 않는 문의 상세 조회 시 HTML 404 오류 페이지가 렌더링된다.")
    @WithMockUser(username = "admin@vintly.co.kr", roles = "ADMIN")
    void detailPage_notFound_renders404() throws Exception {
        given(inquiryFacade.getInquiryDetail(999L))
                .willThrow(new EntityNotFoundException("해당 문의를 찾을 수 없습니다."));

        mockMvc.perform(get("/admin/inquiries/999"))
                .andExpect(status().isNotFound())
                .andExpect(content().string(containsString("해당 문의를 찾을 수 없습니다.")));
    }

    @Test
    @DisplayName("관리자는 CSRF 토큰과 함께 확인 중 전환 및 답변 저장을 수행할 수 있다.")
    @WithMockUser(username = "admin@vintly.co.kr", roles = "ADMIN")
    void inProgressAndReply_callsFacadeAndRedirects() throws Exception {
        mockMvc.perform(post("/admin/inquiries/10/in-progress").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/inquiries/10"))
                .andExpect(flash().attributeExists("successMessage"));
        verify(inquiryFacade).markInProgress(10L);

        mockMvc.perform(post("/admin/inquiries/10/reply")
                        .param("adminReply", "반영 완료했습니다.")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/inquiries/10"))
                .andExpect(flash().attributeExists("successMessage"));
        verify(inquiryFacade).saveReply(10L, "반영 완료했습니다.");
    }

    @Test
    @DisplayName("CSRF 토큰 없이 답변 저장 요청 시 403으로 차단된다.")
    @WithMockUser(username = "admin@vintly.co.kr", roles = "ADMIN")
    void reply_withoutCsrf_returns403() throws Exception {
        mockMvc.perform(post("/admin/inquiries/10/reply")
                        .param("adminReply", "테스트"))
                .andExpect(status().isForbidden());

        verify(inquiryFacade, never()).saveReply(any(), any());
    }

    private InquiryInfo.AdminSummary sampleSummary(Long id, InquiryStatus status) {
        LocalDateTime now = LocalDateTime.of(2027, 1, 1, 15, 0);
        return new InquiryInfo.AdminSummary(
                id,
                7L,
                "신청자닉",
                "user@vintly.co.kr",
                InquiryCategory.FEATURE_REQUEST,
                "필터 기능 요청",
                "장르별 필터를 추가해 주세요.",
                status,
                null,
                null,
                now,
                now
        );
    }
}
