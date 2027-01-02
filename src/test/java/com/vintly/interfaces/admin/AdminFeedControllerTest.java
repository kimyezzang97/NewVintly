package com.vintly.interfaces.admin;

import com.vintly.application.feed.FeedFacade;
import com.vintly.domain.feed.dto.FeedInfo;
import com.vintly.domain.feed.repo.FeedRepository;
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

@WebMvcTest(controllers = AdminFeedController.class)
@Import({SecurityConfig.class, JWTUtil.class, AdminControllerAdvice.class})
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "secret=test-secret-key-for-admin-feed-controller-tests-32-bytes",
        "cors.allowed-origins=https://vintly.co.kr"
})
class AdminFeedControllerTest {

    @Autowired private MockMvc mockMvc;

    @MockitoBean private JpaMetamodelMappingContext jpaMetamodelMappingContext;
    @MockitoBean private MemberRepository memberRepository;
    @MockitoBean private StringRedisTemplate stringRedisTemplate;
    @MockitoBean private FeedRepository feedRepository;
    @MockitoBean private FeedFacade feedFacade;

    @Test
    @DisplayName("관리자 피드 목록 및 상세 화면을 정상 렌더링하고 CSRF 포함 삭제를 처리한다.")
    @WithMockUser(username = "admin@vintly.co.kr", roles = "ADMIN")
    void listDetailAndDeleteFeed() throws Exception {
        LocalDateTime now = LocalDateTime.of(2027, 1, 2, 1, 0);
        given(feedRepository.findAdminFeeds(eq(null), eq(PageRequest.of(0, 15))))
                .willReturn(new PageImpl<>(List.of(
                        new FeedInfo.AdminSummary(5L, 7L, "빈틀리", "성수동 착장", "라이저버브", now)
                )));
        given(feedRepository.countAll()).willReturn(1L);

        mockMvc.perform(get("/admin/feeds"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("성수동 착장")))
                .andExpect(content().string(containsString("라이저버브")));

        given(feedFacade.getFeedDetail(5L, null)).willReturn(new FeedInfo.Detail(
                5L, 7L, "빈틀리", null, false, "성수동 착장",
                new FeedInfo.ShopTag(10L, "라이저버브", "서울특별시", "마포구"),
                List.of(), List.of(), 2L, 0L, false, List.of(), now, now
        ));

        mockMvc.perform(get("/admin/feeds/5"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("성수동 착장")));

        mockMvc.perform(post("/admin/feeds/5/delete").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/feeds"));
        verify(feedFacade).deleteFeedByAdmin(5L);

        mockMvc.perform(post("/admin/feeds/5/delete"))
                .andExpect(status().isForbidden());
        verify(feedFacade, never()).deleteFeedByAdmin(999L);
    }
}
