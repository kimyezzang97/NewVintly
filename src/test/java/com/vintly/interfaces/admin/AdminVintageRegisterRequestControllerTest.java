package com.vintly.interfaces.admin;

import com.vintly.application.admin.AdminVintageRegisterRequestFacade;
import com.vintly.domain.genre.dto.GenreInfo;
import com.vintly.domain.member.repo.MemberRepository;
import com.vintly.domain.vintagerequest.VintageRegisterRequestStatus;
import com.vintly.domain.vintagerequest.dto.VintageRegisterRequestInfo;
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

@WebMvcTest(controllers = AdminVintageRegisterRequestController.class)
@Import({SecurityConfig.class, JWTUtil.class, AdminControllerAdvice.class})
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "secret=test-secret-key-for-admin-shop-request-tests-32-bytes",
        "cors.allowed-origins=https://vintly.co.kr"
})
class AdminVintageRegisterRequestControllerTest {

    @Autowired private MockMvc mockMvc;

    @MockitoBean private JpaMetamodelMappingContext jpaMetamodelMappingContext;
    @MockitoBean private MemberRepository memberRepository;
    @MockitoBean private StringRedisTemplate stringRedisTemplate;
    @MockitoBean private AdminVintageRegisterRequestFacade requestFacade;

    @Test
    @DisplayName("매장 등록 요청 목록 화면은 상태별 카운트와 요청 목록을 렌더링한다.")
    @WithMockUser(username = "admin@vintly.co.kr", roles = "ADMIN")
    void listPage_rendersRequestsAndCounts() throws Exception {
        // Arrange
        VintageRegisterRequestInfo.AdminSummary item = sampleSummary(10L, VintageRegisterRequestStatus.PENDING);
        given(requestFacade.getRequestPage(eq(VintageRegisterRequestStatus.PENDING), eq("밀리언"), eq(PageRequest.of(0, 15))))
                .willReturn(new PageImpl<>(List.of(item), PageRequest.of(0, 15), 1));
        given(requestFacade.getStatusCounts())
                .willReturn(new AdminVintageRegisterRequestFacade.StatusCounts(5, 2, 2, 1));

        // Act & Assert
        mockMvc.perform(get("/admin/vintage-requests")
                        .param("status", "PENDING")
                        .param("keyword", "밀리언"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/html"))
                .andExpect(content().string(containsString("밀리언아카이브")))
                .andExpect(content().string(containsString("홍길동")))
                .andExpect(content().string(containsString("010-1234-5678")))
                .andExpect(content().string(containsString("/admin/vintage-requests/10")));
    }

    @Test
    @DisplayName("매장 등록 요청 상세 화면은 요청 정보, 인스타그램 링크, 개인정보 동의 일시, 새 매장 등록 프리필 링크를 렌더링한다.")
    @WithMockUser(username = "admin@vintly.co.kr", roles = "ADMIN")
    void detailPage_rendersDetailsAndPrefillLink() throws Exception {
        // Arrange
        given(requestFacade.getRequestDetail(10L))
                .willReturn(new AdminVintageRegisterRequestFacade.AdminRequestDetail(
                        sampleSummary(10L, VintageRegisterRequestStatus.PENDING),
                        List.of(
                                new VintageRegisterRequestInfo.Image(1L, "https://vintly.co.kr/images/vintage-request/1.jpg", 0),
                                new VintageRegisterRequestInfo.Image(2L, "https://vintly.co.kr/images/vintage-request/2.jpg", 1)
                        ),
                        List.of(
                                new GenreInfo.Item(1L, "아메카지", 1),
                                new GenreInfo.Item(5L, "스트리트", 5)
                        )
                ));

        // Act & Assert
        mockMvc.perform(get("/admin/vintage-requests/10"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/html"))
                .andExpect(content().string(containsString("밀리언아카이브")))
                .andExpect(content().string(containsString("아메카지")))
                .andExpect(content().string(containsString("스트리트")))
                .andExpect(content().string(containsString("genreIds=1")))
                .andExpect(content().string(containsString("https://www.instagram.com/millionarchive/")))
                .andExpect(content().string(containsString("https://vintly.co.kr/images/vintage-request/1.jpg")))
                .andExpect(content().string(containsString("https://vintly.co.kr/images/vintage-request-proof/p.jpg")))
                .andExpect(content().string(containsString("홍길동")))
                .andExpect(content().string(containsString("010-1234-5678")))
                .andExpect(content().string(containsString("동의함")))
                .andExpect(content().string(containsString("/admin/vintages/new")));
    }

    @Test
    @DisplayName("존재하지 않는 요청 상세 조회 시 HTML 404 오류 페이지가 렌더링된다.")
    @WithMockUser(username = "admin@vintly.co.kr", roles = "ADMIN")
    void detailPage_notFound_rendersHtml404() throws Exception {
        given(requestFacade.getRequestDetail(999L))
                .willThrow(new EntityNotFoundException("해당 매장 등록 요청을 찾을 수 없습니다."));

        mockMvc.perform(get("/admin/vintage-requests/999"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith("text/html"))
                .andExpect(content().string(containsString("해당 매장 등록 요청을 찾을 수 없습니다.")));
    }

    @Test
    @DisplayName("관리자가 승인/반려 POST 시 CSRF 토큰과 함께 파사드를 호출하고 상세 페이지로 리다이렉트한다.")
    @WithMockUser(username = "admin@vintly.co.kr", roles = "ADMIN")
    void approveAndReject_callsFacadeAndRedirects() throws Exception {
        mockMvc.perform(post("/admin/vintage-requests/10/approve")
                        .param("adminMemo", "확인 완료")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/vintage-requests/10"))
                .andExpect(flash().attributeExists("successMessage"));

        verify(requestFacade).approveRequest(10L, "확인 완료");

        mockMvc.perform(post("/admin/vintage-requests/11/reject")
                        .param("adminMemo", "중복 요청")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/vintage-requests/11"))
                .andExpect(flash().attributeExists("successMessage"));

        verify(requestFacade).rejectRequest(11L, "중복 요청");
    }

    @Test
    @DisplayName("CSRF 토큰 없이 승인 POST 시 403으로 차단된다.")
    @WithMockUser(username = "admin@vintly.co.kr", roles = "ADMIN")
    void approve_withoutCsrf_returns403() throws Exception {
        mockMvc.perform(post("/admin/vintage-requests/10/approve"))
                .andExpect(status().isForbidden());

        verify(requestFacade, never()).approveRequest(any(), any());
    }

    private VintageRegisterRequestInfo.AdminSummary sampleSummary(Long id, VintageRegisterRequestStatus status) {
        LocalDateTime now = LocalDateTime.of(2027, 1, 1, 10, 30);
        return new VintageRegisterRequestInfo.AdminSummary(
                id,
                7L,
                "신청자닉",
                "user@vintly.co.kr",
                "밀리언아카이브",
                "서울 성동구 성수이로 152 2층",
                "@millionarchive",
                "홍길동",
                "010-1234-5678",
                "https://vintly.co.kr/images/vintage-request-proof/p.jpg",
                true,
                now,
                status,
                null,
                now,
                now
        );
    }
}
