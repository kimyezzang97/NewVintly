package com.vintly.interfaces.admin;

import com.vintly.application.admin.AdminMemberFacade;
import com.vintly.domain.member.Use;
import com.vintly.domain.member.entity.Member;
import com.vintly.domain.member.repo.MemberRepository;
import com.vintly.infra.config.jwt.JWTUtil;
import com.vintly.infra.config.security.SecurityConfig;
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

import java.util.List;

import static org.hamcrest.Matchers.containsString;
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

@WebMvcTest(controllers = AdminMemberController.class)
@Import({SecurityConfig.class, JWTUtil.class, AdminControllerAdvice.class})
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "secret=test-secret-key-for-admin-member-tests-must-be-32-bytes",
        "cors.allowed-origins=https://vintly.co.kr"
})
class AdminMemberControllerTest {

    @Autowired private MockMvc mockMvc;

    @MockitoBean private JpaMetamodelMappingContext jpaMetamodelMappingContext;
    @MockitoBean private MemberRepository memberRepository;
    @MockitoBean private StringRedisTemplate stringRedisTemplate;
    @MockitoBean private AdminMemberFacade adminMemberFacade;

    @Test
    @DisplayName("회원 목록 화면은 검색·상태 필터와 상태별 건수를 렌더링하며 본인 계정에 본인 뱃지를 표시한다.")
    @WithMockUser(username = "admin@vintly.co.kr", roles = "ADMIN")
    void list_rendersMembersAndSelfBadge() throws Exception {
        Member admin = new Member(1L, "admin@vintly.co.kr", "pw", "관리자", null, "ROLE_ADMIN", Use.Y, null, null);
        Member user = new Member(2L, "user@vintly.co.kr", "pw", "빈티지유저", null, "ROLE_USER", Use.Y, null, null);

        given(adminMemberFacade.getMemberPage(eq("vintly"), eq(Use.Y), any()))
                .willReturn(new PageImpl<>(List.of(admin, user), PageRequest.of(0, 15), 2));
        given(adminMemberFacade.getStatusCounts())
                .willReturn(new AdminMemberFacade.MemberStatusCounts(10, 8, 1, 1));

        mockMvc.perform(get("/admin/members").param("keyword", "vintly").param("status", "Y"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/html"))
                .andExpect(content().string(containsString("admin@vintly.co.kr")))
                .andExpect(content().string(containsString("본인")))
                .andExpect(content().string(containsString("본인 계정은 변경할 수 없습니다")))
                .andExpect(content().string(containsString("빈티지유저")));
    }

    @Test
    @DisplayName("회원 추방 POST 시 banMember를 호출하고 목록으로 리다이렉트한다.")
    @WithMockUser(username = "admin@vintly.co.kr", roles = "ADMIN")
    void ban_callsFacadeAndRedirects() throws Exception {
        mockMvc.perform(post("/admin/members/2/ban").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/members"))
                .andExpect(flash().attributeExists("successMessage"));

        verify(adminMemberFacade).banMember(2L, "admin@vintly.co.kr");
    }

    @Test
    @DisplayName("자기 자신 추방 시도 시 errorMessage 플래시와 함께 리다이렉트한다.")
    @WithMockUser(username = "admin@vintly.co.kr", roles = "ADMIN")
    void ban_self_setsErrorFlash() throws Exception {
        willThrow(new IllegalStateException("자기 자신은 추방할 수 없습니다."))
                .given(adminMemberFacade).banMember(1L, "admin@vintly.co.kr");

        mockMvc.perform(post("/admin/members/1/ban").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/members"))
                .andExpect(flash().attribute("errorMessage", "자기 자신은 추방할 수 없습니다."));
    }

    @Test
    @DisplayName("회원 추방 해제 POST 시 unbanMember를 호출하고 복구 상태 메시지와 함께 목록으로 리다이렉트한다.")
    @WithMockUser(username = "admin@vintly.co.kr", roles = "ADMIN")
    void unban_callsFacadeAndRedirects() throws Exception {
        given(adminMemberFacade.unbanMember(2L)).willReturn(Use.Y);

        mockMvc.perform(post("/admin/members/2/unban").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/members"))
                .andExpect(flash().attribute("successMessage", "회원 추방이 해제되어 사용(Y) 상태로 복구되었습니다."));

        verify(adminMemberFacade).unbanMember(2L);
    }

    @Test
    @DisplayName("권한 변경 POST 시 changeRole을 호출하고 목록으로 리다이렉트한다.")
    @WithMockUser(username = "admin@vintly.co.kr", roles = "ADMIN")
    void changeRole_callsFacadeAndRedirects() throws Exception {
        mockMvc.perform(post("/admin/members/2/role")
                        .param("role", "ROLE_ADMIN")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/members"))
                .andExpect(flash().attributeExists("successMessage"));

        verify(adminMemberFacade).changeRole(2L, "ROLE_ADMIN", "admin@vintly.co.kr");
    }

    @Test
    @DisplayName("CSRF 토큰 없이 추방 POST 요청 시 403으로 차단된다.")
    @WithMockUser(username = "admin@vintly.co.kr", roles = "ADMIN")
    void ban_withoutCsrf_returns403() throws Exception {
        mockMvc.perform(post("/admin/members/2/ban"))
                .andExpect(status().isForbidden());

        verify(adminMemberFacade, never()).banMember(any(), any());
    }
}
