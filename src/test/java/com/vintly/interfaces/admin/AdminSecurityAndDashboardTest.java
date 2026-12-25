package com.vintly.interfaces.admin;

import com.vintly.application.admin.AdminDashboardFacade;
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
import org.springframework.data.jpa.mapping.JpaMetamodelMappingContext;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.stereotype.Controller;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.BDDMockito.given;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Phase 0: /admin/** 전용 SecurityFilterChain(세션·FormLogin·CSRF)과
 * 기존 /api/** JWT Stateless 필터체인이 서로 충돌 없이 동작하는지 검증한다.
 */
@WebMvcTest(controllers = {
        AdminDashboardController.class,
        AdminSecurityAndDashboardTest.StubAdminErrorController.class,
        AdminSecurityAndDashboardTest.StubApiController.class
})
@Import({
        SecurityConfig.class,
        JWTUtil.class,
        AdminControllerAdvice.class,
        AdminSecurityAndDashboardTest.StubAdminErrorController.class,
        AdminSecurityAndDashboardTest.StubApiController.class
})
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "secret=test-secret-key-for-admin-security-tests-must-be-32-bytes",
        "cors.allowed-origins=https://vintly.co.kr,http://localhost:3000"
})
class AdminSecurityAndDashboardTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JWTUtil jwtUtil;

    @MockitoBean private JpaMetamodelMappingContext jpaMetamodelMappingContext;
    @MockitoBean private MemberRepository memberRepository;
    @MockitoBean private StringRedisTemplate stringRedisTemplate;
    @MockitoBean private AdminDashboardFacade adminDashboardFacade;

    @Controller
    static class StubAdminErrorController {
        @GetMapping("/admin/test-not-found")
        String triggerNotFound() {
            throw new EntityNotFoundException("테스트 대상이 없습니다.");
        }
    }

    @RestController
    static class StubApiController {
        @PostMapping("/api/v1/vintages")
        String createVintage() {
            return "created";
        }
    }

    @Test
    @DisplayName("비로그인 사용자가 /admin 접근 시 /admin/login으로 리다이렉트된다.")
    void unauthenticatedAccessRedirectsToAdminLogin() throws Exception {
        mockMvc.perform(get("/admin"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/admin/login"));
    }

    @Test
    @DisplayName("/admin/login은 비로그인 상태에서도 200으로 열리고 CSRF 토큰이 포함된 로그인 폼을 렌더링한다.")
    void adminLoginPageIsPublicWithCsrfForm() throws Exception {
        mockMvc.perform(get("/admin/login"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/html"))
                .andExpect(content().string(containsString("name=\"email\"")))
                .andExpect(content().string(containsString("name=\"password\"")))
                .andExpect(content().string(containsString("name=\"_csrf\"")));
    }

    @Test
    @DisplayName("일반 사용자(ROLE_USER)가 /admin 접근 시 /admin/login?denied=true로 리다이렉트된다.")
    @WithMockUser(username = "user@vintly.co.kr", roles = "USER")
    void roleUserIsRedirectedToLoginDenied() throws Exception {
        mockMvc.perform(get("/admin"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/login?denied=true"));
    }

    @Test
    @DisplayName("관리자(ROLE_ADMIN)는 /admin 대시보드에 200 OK로 진입하고 실데이터 통계와 최근 미처리 신고가 렌더링된다.")
    @WithMockUser(username = "admin@vintly.co.kr", roles = "ADMIN")
    void roleAdminCanAccessDashboard() throws Exception {
        ReportInfo.AdminSummary recentReport = new ReportInfo.AdminSummary(
                42L, 3L, "신고자", "r@test.com", ReportTargetType.BOARD, 7L,
                ReportReason.SPAM, "광고 게시글입니다", ReportStatus.PENDING,
                java.time.LocalDateTime.of(2026, 12, 25, 12, 0),
                java.time.LocalDateTime.of(2026, 12, 25, 12, 0));
        given(adminDashboardFacade.getDashboardStats()).willReturn(
                new AdminDashboardFacade.DashboardStats(123, 4, 567, 89, 12, java.util.List.of(recentReport)));

        mockMvc.perform(get("/admin"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/html"))
                .andExpect(content().string(containsString("Vintly Admin")))
                .andExpect(content().string(containsString("offcanvas-lg")))
                .andExpect(content().string(containsString("admin@vintly.co.kr")))
                .andExpect(content().string(containsString("123")))
                .andExpect(content().string(containsString("567")))
                .andExpect(content().string(containsString("광고 게시글입니다")))
                .andExpect(content().string(containsString("/admin/reports/42")));
    }

    @Test
    @DisplayName("/admin/** POST 요청은 CSRF 토큰이 없으면 403으로 차단된다.")
    @WithMockUser(username = "admin@vintly.co.kr", roles = "ADMIN")
    void adminPostWithoutCsrfIsForbidden() throws Exception {
        mockMvc.perform(post("/admin/logout"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("/admin/logout에 유효한 CSRF 토큰으로 POST하면 로그아웃 후 /admin/login?logout=true로 이동한다.")
    @WithMockUser(username = "admin@vintly.co.kr", roles = "ADMIN")
    void adminLogoutWithCsrfRedirectsToLogin() throws Exception {
        mockMvc.perform(post("/admin/logout").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/login?logout=true"));
    }

    @Test
    @DisplayName("기존 /api/** JWT Stateless 경로는 CSRF 토큰 없이도 기존처럼 정상 동작한다.")
    void apiJwtChainRemainsUnaffectedByAdminCsrf() throws Exception {
        String adminToken = jwtUtil.createJwt("access", "admin@vintly.co.kr", "ROLE_ADMIN", 1L, 60_000L);

        mockMvc.perform(post("/api/v1/vintages").header("access", adminToken))
                .andExpect(status().isOk())
                .andExpect(content().string("created"));
    }

    @Test
    @DisplayName("관리자 화면에서 EntityNotFoundException이 발생하면 JSON이 아닌 HTML 404 오류 페이지가 렌더링된다.")
    @WithMockUser(username = "admin@vintly.co.kr", roles = "ADMIN")
    void adminErrorRendersHtmlErrorPageInsteadOfJson() throws Exception {
        mockMvc.perform(get("/admin/test-not-found"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith("text/html"))
                .andExpect(content().string(containsString("테스트 대상이 없습니다.")));
    }

    @Test
    @DisplayName("/favicon.ico와 /admin/img/favicon.png는 비로그인 상태에서도 200 OK로 서빙된다.")
    void faviconIsPermittedWithoutAuth() throws Exception {
        mockMvc.perform(get("/favicon.ico"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/admin/img/favicon.png"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/admin/login"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/favicon.ico")))
                .andExpect(content().string(containsString("/admin/img/favicon.png")));
    }

    @Test
    @DisplayName("/robots.txt는 비로그인 상태에서도 200 OK로 서빙되며 /admin/, /api/, /swagger-ui/ 크롤링을 차단한다.")
    void robotsTxtIsPermittedAndDisallowsAdminAndApi() throws Exception {
        mockMvc.perform(get("/robots.txt"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Disallow: /admin/")))
                .andExpect(content().string(containsString("Disallow: /api/")))
                .andExpect(content().string(containsString("Disallow: /swagger-ui/")));
    }
}
