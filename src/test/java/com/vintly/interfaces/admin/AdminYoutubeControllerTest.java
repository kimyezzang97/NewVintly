package com.vintly.interfaces.admin;

import com.vintly.domain.member.repo.MemberRepository;
import com.vintly.domain.youtube.dto.YoutubeLinkInfo;
import com.vintly.domain.youtube.entity.YoutubeLink;
import com.vintly.domain.youtube.service.YoutubeLinkService;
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
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = AdminYoutubeController.class)
@Import({SecurityConfig.class, JWTUtil.class, AdminControllerAdvice.class})
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "secret=test-secret-key-for-admin-youtube-tests-must-be-32-bytes",
        "cors.allowed-origins=https://vintly.co.kr"
})
class AdminYoutubeControllerTest {

    @Autowired private MockMvc mockMvc;

    @MockitoBean private JpaMetamodelMappingContext jpaMetamodelMappingContext;
    @MockitoBean private MemberRepository memberRepository;
    @MockitoBean private StringRedisTemplate stringRedisTemplate;
    @MockitoBean private YoutubeLinkService youtubeLinkService;

    @Test
    @DisplayName("유튜브 URL 형식(watch, youtu.be, shorts, live)에서 썸네일 URL을 정확히 추출한다.")
    void extractThumbnailUrl_supportsMultipleFormats() {
        assertThat(AdminYoutubeController.extractThumbnailUrl("https://www.youtube.com/watch?v=dQw4w9WgXcQ"))
                .isEqualTo("https://img.youtube.com/vi/dQw4w9WgXcQ/mqdefault.jpg");
        assertThat(AdminYoutubeController.extractThumbnailUrl("https://youtu.be/dQw4w9WgXcQ?si=abc"))
                .isEqualTo("https://img.youtube.com/vi/dQw4w9WgXcQ/mqdefault.jpg");
        assertThat(AdminYoutubeController.extractThumbnailUrl("https://www.youtube.com/shorts/dQw4w9WgXcQ"))
                .isEqualTo("https://img.youtube.com/vi/dQw4w9WgXcQ/mqdefault.jpg");
        assertThat(AdminYoutubeController.extractThumbnailUrl("https://www.youtube.com/live/dQw4w9WgXcQ"))
                .isEqualTo("https://img.youtube.com/vi/dQw4w9WgXcQ/mqdefault.jpg");
        assertThat(AdminYoutubeController.extractThumbnailUrl("https://example.com/other")).isNull();
    }

    @Test
    @DisplayName("유튜브 링크 목록 화면은 썸네일·AD 뱃지·제목을 렌더링한다.")
    @WithMockUser(username = "admin@vintly.co.kr", roles = "ADMIN")
    void list_rendersLinksAndThumbnails() throws Exception {
        YoutubeLinkInfo.YoutubeLinkSummary item = new YoutubeLinkInfo.YoutubeLinkSummary(
                1L, "https://www.youtube.com/watch?v=dQw4w9WgXcQ", "성수 빈티지 투어", "추천 매장 5곳", true,
                LocalDateTime.of(2026, 12, 25, 10, 0), LocalDateTime.of(2026, 12, 25, 10, 0));

        given(youtubeLinkService.getYoutubeLinkList(any()))
                .willReturn(new PageImpl<>(List.of(item), PageRequest.of(0, 12), 1));

        mockMvc.perform(get("/admin/youtube-links"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/html"))
                .andExpect(content().string(containsString("성수 빈티지 투어")))
                .andExpect(content().string(containsString("https://img.youtube.com/vi/dQw4w9WgXcQ/mqdefault.jpg")))
                .andExpect(content().string(containsString("AD")));
    }

    @Test
    @DisplayName("유효한 유튜브 링크 등록 POST 시 create를 호출하고 목록으로 리다이렉트한다.")
    @WithMockUser(username = "admin@vintly.co.kr", roles = "ADMIN")
    void create_callsServiceAndRedirects() throws Exception {
        mockMvc.perform(post("/admin/youtube-links")
                        .param("url", "https://youtu.be/dQw4w9WgXcQ")
                        .param("title", "빈티지 하울")
                        .param("description", "연남동 투어")
                        .param("ad", "true")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/youtube-links"))
                .andExpect(flash().attributeExists("successMessage"));

        verify(youtubeLinkService).create("https://youtu.be/dQw4w9WgXcQ", "빈티지 하울", "연남동 투어", true);
    }

    @Test
    @DisplayName("유튜브 등록 폼은 백틱 없이 code 태그 안내 문구와 실시간 썸네일 미리보기 영역을 렌더링한다.")
    @WithMockUser(username = "admin@vintly.co.kr", roles = "ADMIN")
    void createForm_rendersCodeGuideAndPreviewArea() throws Exception {
        mockMvc.perform(get("/admin/youtube-links/new"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<code>watch?v=</code>")))
                .andExpect(content().string(not(containsString("`watch?v=`"))))
                .andExpect(content().string(containsString("youtubePreviewBox")));
    }

    @Test
    @DisplayName("유튜브가 아닌 일반 URL이나 잘못된 스킴으로 등록 시도 시 검증 오류와 함께 폼 화면을 유지한다.")
    @WithMockUser(username = "admin@vintly.co.kr", roles = "ADMIN")
    void create_nonYoutubeUrl_returnsFormWithError() throws Exception {
        mockMvc.perform(post("/admin/youtube-links")
                        .param("url", "https://example.com/not-youtube")
                        .param("title", "일반 사이트 링크")
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("올바른 유튜브 영상 URL")));

        verify(youtubeLinkService, never()).create(any(), any(), any(), any(Boolean.class));
    }

    @Test
    @DisplayName("유튜브 링크 수정 폼은 기존 값을 로드해 렌더링한다.")
    @WithMockUser(username = "admin@vintly.co.kr", roles = "ADMIN")
    void editForm_rendersExistingLink() throws Exception {
        YoutubeLink link = YoutubeLink.create("https://youtu.be/dQw4w9WgXcQ", "기존 제목", "기존 설명", false);
        ReflectionTestUtils.setField(link, "youtubeLinkId", 5L);
        given(youtubeLinkService.findById(5L)).willReturn(link);

        mockMvc.perform(get("/admin/youtube-links/5/edit"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("기존 제목")))
                .andExpect(content().string(containsString("https://youtu.be/dQw4w9WgXcQ")));
    }

    @Test
    @DisplayName("존재하지 않는 유튜브 링크 수정 폼 요청 시 HTML 404를 렌더링한다.")
    @WithMockUser(username = "admin@vintly.co.kr", roles = "ADMIN")
    void editForm_notFound_rendersHtml404() throws Exception {
        given(youtubeLinkService.findById(999L))
                .willThrow(new EntityNotFoundException("해당 유튜브 링크를 찾을 수 없습니다."));

        mockMvc.perform(get("/admin/youtube-links/999/edit"))
                .andExpect(status().isNotFound())
                .andExpect(content().string(containsString("해당 유튜브 링크를 찾을 수 없습니다.")));
    }

    @Test
    @DisplayName("유튜브 링크 수정 POST 시 update를 호출하고 목록으로 리다이렉트한다.")
    @WithMockUser(username = "admin@vintly.co.kr", roles = "ADMIN")
    void update_callsServiceAndRedirects() throws Exception {
        mockMvc.perform(post("/admin/youtube-links/5")
                        .param("url", "https://youtu.be/dQw4w9WgXcQ")
                        .param("title", "수정된 제목")
                        .param("description", "")
                        .param("ad", "false")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/youtube-links"))
                .andExpect(flash().attributeExists("successMessage"));

        verify(youtubeLinkService).update(5L, "https://youtu.be/dQw4w9WgXcQ", "수정된 제목", null, false);
    }

    @Test
    @DisplayName("유튜브 링크 삭제 POST 시 delete를 호출하고 목록으로 리다이렉트한다.")
    @WithMockUser(username = "admin@vintly.co.kr", roles = "ADMIN")
    void delete_callsServiceAndRedirects() throws Exception {
        mockMvc.perform(post("/admin/youtube-links/5/delete").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/youtube-links"))
                .andExpect(flash().attributeExists("successMessage"));

        verify(youtubeLinkService).delete(5L);
    }

    @Test
    @DisplayName("CSRF 토큰 없이 삭제 POST 요청 시 403으로 차단된다.")
    @WithMockUser(username = "admin@vintly.co.kr", roles = "ADMIN")
    void delete_withoutCsrf_returns403() throws Exception {
        mockMvc.perform(post("/admin/youtube-links/5/delete"))
                .andExpect(status().isForbidden());

        verify(youtubeLinkService, never()).delete(any());
    }
}
