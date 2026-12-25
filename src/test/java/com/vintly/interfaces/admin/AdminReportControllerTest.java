package com.vintly.interfaces.admin;

import com.vintly.application.admin.AdminReportFacade;
import com.vintly.domain.member.repo.MemberRepository;
import com.vintly.domain.report.ReportReason;
import com.vintly.domain.report.ReportStatus;
import com.vintly.domain.report.ReportTargetType;
import com.vintly.domain.report.dto.ReportInfo;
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
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = AdminReportController.class)
@Import({SecurityConfig.class, JWTUtil.class, AdminControllerAdvice.class})
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "secret=test-secret-key-for-admin-report-tests-must-be-32-bytes",
        "cors.allowed-origins=https://vintly.co.kr"
})
class AdminReportControllerTest {

    @Autowired private MockMvc mockMvc;

    @MockitoBean private JpaMetamodelMappingContext jpaMetamodelMappingContext;
    @MockitoBean private MemberRepository memberRepository;
    @MockitoBean private StringRedisTemplate stringRedisTemplate;
    @MockitoBean private AdminReportFacade adminReportFacade;

    @Test
    @DisplayName("신고 목록 화면은 상태 탭 건수와 필터링된 신고 목록을 렌더링한다.")
    @WithMockUser(username = "admin@vintly.co.kr", roles = "ADMIN")
    void list_rendersCountsAndFilteredReports() throws Exception {
        ReportInfo.AdminSummary item = new ReportInfo.AdminSummary(
                10L, 2L, "신고자닉", "r@test.com", ReportTargetType.BOARD, 55L,
                ReportReason.SPAM, "도배 광고입니다", ReportStatus.PENDING,
                LocalDateTime.of(2026, 12, 25, 12, 0), LocalDateTime.of(2026, 12, 25, 12, 0));

        given(adminReportFacade.getReportPage(eq(ReportStatus.PENDING), eq(ReportTargetType.BOARD), any()))
                .willReturn(new PageImpl<>(List.of(item), PageRequest.of(0, 15), 1));
        given(adminReportFacade.getStatusCounts())
                .willReturn(new AdminReportFacade.ReportStatusCounts(10, 4, 3, 3));

        mockMvc.perform(get("/admin/reports")
                        .param("status", "PENDING")
                        .param("targetType", "BOARD"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/html"))
                .andExpect(content().string(containsString("신고자닉")))
                .andExpect(content().string(containsString("광고·스팸")))
                .andExpect(content().string(containsString("/admin/reports/10")));
    }

    @Test
    @DisplayName("신고 상세 화면은 신고 정보와 대상 콘텐츠 원문, 처리 버튼을 렌더링한다.")
    @WithMockUser(username = "admin@vintly.co.kr", roles = "ADMIN")
    void detail_rendersReportAndTargetPreview() throws Exception {
        ReportInfo.AdminSummary summary = new ReportInfo.AdminSummary(
                10L, null, null, null, ReportTargetType.BOARD, 55L,
                ReportReason.ABUSE, "욕설이 심합니다", ReportStatus.PENDING,
                LocalDateTime.of(2026, 12, 25, 12, 0), LocalDateTime.of(2026, 12, 25, 12, 0));
        AdminReportFacade.TargetPreview target = new AdminReportFacade.TargetPreview(
                true, "게시글", "문제유저", "문제 제목", "문제 본문",
                LocalDateTime.of(2026, 12, 25, 11, 0), "/admin/boards/55");

        given(adminReportFacade.getReportDetail(10L))
                .willReturn(new AdminReportFacade.AdminReportDetail(summary, target));

        mockMvc.perform(get("/admin/reports/10"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("탈퇴회원")))
                .andExpect(content().string(containsString("욕설이 심합니다")))
                .andExpect(content().string(containsString("문제 제목")))
                .andExpect(content().string(containsString("/admin/boards/55")))
                .andExpect(content().string(containsString("승인 + 대상 삭제")))
                .andExpect(content().string(containsString("resolveReportModal")))
                .andExpect(content().string(containsString("기각")));
    }

    @Test
    @DisplayName("이미 처리 완료된 신고에서 원문이 삭제된 경우 '신고 상태만 승인/기각' 안내 문구를 노출하지 않는다.")
    @WithMockUser(username = "admin@vintly.co.kr", roles = "ADMIN")
    void detail_resolvedWithDeletedTarget_hidesPendingOnlyNotice() throws Exception {
        ReportInfo.AdminSummary summary = new ReportInfo.AdminSummary(
                11L, 2L, "신고자", "r@test.com", ReportTargetType.BOARD, 55L,
                ReportReason.ABUSE, "욕설", ReportStatus.ACCEPTED,
                LocalDateTime.of(2026, 12, 25, 12, 0), LocalDateTime.of(2026, 12, 25, 12, 5));
        AdminReportFacade.TargetPreview deleted = AdminReportFacade.TargetPreview.deleted(ReportTargetType.BOARD);

        given(adminReportFacade.getReportDetail(11L))
                .willReturn(new AdminReportFacade.AdminReportDetail(summary, deleted));

        mockMvc.perform(get("/admin/reports/11"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("이미 삭제된 콘텐츠입니다.")))
                .andExpect(content().string(not(containsString("신고 상태만 승인/기각 처리할 수 있습니다."))));
    }

    @Test
    @DisplayName("존재하지 않는 신고 상세 요청 시 HTML 404 오류 페이지가 렌더링된다.")
    @WithMockUser(username = "admin@vintly.co.kr", roles = "ADMIN")
    void detail_notFound_rendersHtml404() throws Exception {
        given(adminReportFacade.getReportDetail(999L))
                .willThrow(new EntityNotFoundException("해당 신고 내역을 찾을 수 없습니다."));

        mockMvc.perform(get("/admin/reports/999"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith("text/html"))
                .andExpect(content().string(containsString("해당 신고 내역을 찾을 수 없습니다.")));
    }

    @Test
    @DisplayName("신고 승인+삭제 POST 시 acceptReport(id, true)를 호출하고 상세 페이지로 리다이렉트한다.")
    @WithMockUser(username = "admin@vintly.co.kr", roles = "ADMIN")
    void accept_withDeleteTarget_callsFacadeAndRedirects() throws Exception {
        mockMvc.perform(post("/admin/reports/10/accept")
                        .param("deleteTarget", "true")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/reports/10"))
                .andExpect(flash().attributeExists("successMessage"));

        verify(adminReportFacade).acceptReport(10L, true);
    }

    @Test
    @DisplayName("이미 처리된 신고를 재승인하면 errorMessage 플래시와 함께 상세로 리다이렉트한다.")
    @WithMockUser(username = "admin@vintly.co.kr", roles = "ADMIN")
    void accept_alreadyResolved_setsErrorFlash() throws Exception {
        willThrow(new IllegalStateException("이미 처리된 신고입니다."))
                .given(adminReportFacade).acceptReport(10L, false);

        mockMvc.perform(post("/admin/reports/10/accept").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/reports/10"))
                .andExpect(flash().attribute("errorMessage", "이미 처리된 신고입니다."));
    }

    @Test
    @DisplayName("신고 기각 POST 시 rejectReport를 호출하고 상세 페이지로 리다이렉트한다.")
    @WithMockUser(username = "admin@vintly.co.kr", roles = "ADMIN")
    void reject_callsFacadeAndRedirects() throws Exception {
        mockMvc.perform(post("/admin/reports/10/reject").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/reports/10"))
                .andExpect(flash().attributeExists("successMessage"));

        verify(adminReportFacade).rejectReport(10L);
    }

    @Test
    @DisplayName("CSRF 토큰 없이 신고 승인 요청 시 403으로 차단된다.")
    @WithMockUser(username = "admin@vintly.co.kr", roles = "ADMIN")
    void accept_withoutCsrf_returns403() throws Exception {
        mockMvc.perform(post("/admin/reports/10/accept"))
                .andExpect(status().isForbidden());

        verify(adminReportFacade, never()).acceptReport(any(), eq(false));
    }
}
