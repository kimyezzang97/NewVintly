package com.vintly.interfaces.admin;

import com.vintly.domain.genre.dto.GenreInfo;
import com.vintly.domain.genre.service.GenreService;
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
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = AdminGenreController.class)
@Import({SecurityConfig.class, JWTUtil.class, AdminControllerAdvice.class})
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "secret=test-secret-key-for-admin-genre-controller-32-bytes",
        "cors.allowed-origins=https://vintly.co.kr"
})
class AdminGenreControllerTest {

    @Autowired private MockMvc mockMvc;

    @MockitoBean private JpaMetamodelMappingContext jpaMetamodelMappingContext;
    @MockitoBean private MemberRepository memberRepository;
    @MockitoBean private StringRedisTemplate stringRedisTemplate;
    @MockitoBean private GenreService genreService;

    @Test
    @DisplayName("장르 관리 목록 화면은 등록된 장르와 연결 매장 수를 렌더링한다.")
    @WithMockUser(username = "admin@vintly.co.kr", roles = "ADMIN")
    void listPage_rendersGenresAndShopCounts() throws Exception {
        given(genreService.findAdminGenreSummaries()).willReturn(List.of(
                new GenreInfo.AdminSummary(1L, "아메카지", 1, 4L),
                new GenreInfo.AdminSummary(2L, "워크웨어", 2, 0L)
        ));

        mockMvc.perform(get("/admin/genres"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/html"))
                .andExpect(content().string(containsString("아메카지")))
                .andExpect(content().string(containsString("워크웨어")))
                .andExpect(content().string(containsString("4곳")));
    }

    @Test
    @DisplayName("관리자는 CSRF 토큰과 함께 장르를 추가·수정·삭제할 수 있다.")
    @WithMockUser(username = "admin@vintly.co.kr", roles = "ADMIN")
    void createUpdateDelete_callsServiceAndRedirects() throws Exception {
        mockMvc.perform(post("/admin/genres")
                        .param("name", "테크웨어")
                        .param("sortOrder", "18")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/genres"))
                .andExpect(flash().attributeExists("successMessage"));
        verify(genreService).createGenre("테크웨어", 18);

        mockMvc.perform(post("/admin/genres/1")
                        .param("name", "아메카지")
                        .param("sortOrder", "1")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/genres"))
                .andExpect(flash().attributeExists("successMessage"));
        verify(genreService).updateGenre(1L, "아메카지", 1);

        mockMvc.perform(post("/admin/genres/1/delete").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/genres"))
                .andExpect(flash().attributeExists("successMessage"));
        verify(genreService).deleteGenre(1L);
    }

    @Test
    @DisplayName("CSRF 토큰 없이 장르 추가/삭제 요청 시 403으로 차단된다.")
    @WithMockUser(username = "admin@vintly.co.kr", roles = "ADMIN")
    void createOrDelete_withoutCsrf_returns403() throws Exception {
        mockMvc.perform(post("/admin/genres")
                        .param("name", "테크웨어")
                        .param("sortOrder", "18"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/admin/genres/1/delete"))
                .andExpect(status().isForbidden());

        verify(genreService, never()).createGenre(any(), anyInt());
        verify(genreService, never()).deleteGenre(any());
    }
}
