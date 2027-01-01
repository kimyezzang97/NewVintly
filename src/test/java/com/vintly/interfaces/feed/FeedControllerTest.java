package com.vintly.interfaces.feed;

import com.vintly.application.feed.FeedFacade;
import com.vintly.domain.feed.dto.FeedInfo;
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
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = FeedController.class)
@Import({SecurityConfig.class, JWTUtil.class})
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "secret=test-secret-key-for-feed-controller-tests-must-be-32-bytes",
        "cors.allowed-origins=https://vintly.co.kr,http://localhost:3000"
})
class FeedControllerTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JWTUtil jwtUtil;

    @MockitoBean private JpaMetamodelMappingContext jpaMetamodelMappingContext;
    @MockitoBean private MemberRepository memberRepository;
    @MockitoBean private StringRedisTemplate stringRedisTemplate;
    @MockitoBean private FeedFacade feedFacade;

    @Test
    @DisplayName("GET /api/v1/feeds는 비로그인도 조회 가능하지만 /api/v1/feeds/following은 401을 반환한다.")
    void explorePublicAndFollowingRequiresAuth() throws Exception {
        LocalDateTime now = LocalDateTime.of(2027, 1, 2, 1, 0);
        FeedInfo.Summary item = new FeedInfo.Summary(
                10L, 1L, "빈틀리", null, false, "오늘의 코디", null,
                List.of(), List.of(new FeedInfo.Image(1L, "https://vintly.co.kr/images/feed/1.jpg", 0)),
                3L, 1L, false, now, now
        );
        given(feedFacade.getExploreFeeds(isNull(), eq(12), isNull(), isNull(), isNull()))
                .willReturn(new FeedInfo.SliceResult(List.of(item), false, null));

        mockMvc.perform(get("/api/v1/feeds"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.items[0].feedId").value(10));

        mockMvc.perform(get("/api/v1/feeds/following"))
                .andExpect(status().isUnauthorized());

        String token = jwtUtil.createJwt("access", "user@vintly.co.kr", "ROLE_USER", 7L, 60_000L);
        given(feedFacade.getFollowingFeeds(isNull(), anyInt(), eq(7L)))
                .willReturn(new FeedInfo.SliceResult(List.of(item), false, null));

        mockMvc.perform(get("/api/v1/feeds/following").header("access", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].feedId").value(10));
    }

    @Test
    @DisplayName("로그인 사용자는 사진·내용·선택 매장·최대 3개 장르로 피드를 작성할 수 있고, 장르 4개는 400을 반환한다.")
    void createFeed_validAndOverGenreLimit() throws Exception {
        String token = jwtUtil.createJwt("access", "user@vintly.co.kr", "ROLE_USER", 7L, 60_000L);
        MockMultipartFile img = new MockMultipartFile("images", "fit.jpg", "image/jpeg", new byte[]{1, 2, 3});

        given(feedFacade.createFeed(eq(7L), eq("득템 착샷"), anyList(), eq(10L), eq(List.of(1L, 2L))))
                .willReturn(88L);

        mockMvc.perform(multipart("/api/v1/feeds")
                        .file(img)
                        .header("access", token)
                        .param("content", "득템 착샷")
                        .param("vintageId", "10")
                        .param("genreIds", "1", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.feedId").value(88));

        mockMvc.perform(multipart("/api/v1/feeds")
                        .file(img)
                        .header("access", token)
                        .param("content", "장르 초과")
                        .param("genreIds", "1", "2", "3", "4"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value(400));

        verify(feedFacade, never()).createFeed(eq(7L), eq("장르 초과"), any(), any(), any());
    }
}
