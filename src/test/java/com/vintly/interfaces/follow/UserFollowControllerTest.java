package com.vintly.interfaces.follow;

import com.vintly.application.feed.FeedFacade;
import com.vintly.application.follow.UserProfileFacade;
import com.vintly.domain.follow.dto.FollowInfo;
import com.vintly.domain.follow.service.MemberFollowService;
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
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = UserFollowController.class)
@Import({SecurityConfig.class, JWTUtil.class})
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "secret=test-secret-key-for-user-follow-controller-tests-32-bytes",
        "cors.allowed-origins=https://vintly.co.kr,http://localhost:3000"
})
class UserFollowControllerTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JWTUtil jwtUtil;

    @MockitoBean private JpaMetamodelMappingContext jpaMetamodelMappingContext;
    @MockitoBean private MemberRepository memberRepository;
    @MockitoBean private StringRedisTemplate stringRedisTemplate;
    @MockitoBean private MemberFollowService memberFollowService;
    @MockitoBean private UserProfileFacade userProfileFacade;
    @MockitoBean private FeedFacade feedFacade;

    @Test
    @DisplayName("유저 검색과 프로필 조회는 비로그인도 가능하며 팔로우/언팔로우는 로그인 필수이다.")
    void searchAndProfilePublic_followRequiresAuth() throws Exception {
        given(memberFollowService.searchUsers("빈티지", null)).willReturn(List.of(
                new FollowInfo.UserSummary(2L, "빈티지러버", null, "아메카지 좋아해요", false)
        ));
        given(userProfileFacade.getUserProfile(2L, null)).willReturn(
                new FollowInfo.UserProfile(2L, "빈티지러버", null, "아메카지 좋아해요", 3L, 12L, 5L, false, false, false, false)
        );

        mockMvc.perform(get("/api/v1/users/search").param("keyword", "빈티지"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].nickname").value("빈티지러버"));

        mockMvc.perform(get("/api/v1/users/2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.followerCount").value(12));

        mockMvc.perform(post("/api/v1/users/2/follow"))
                .andExpect(status().isUnauthorized());

        String token = jwtUtil.createJwt("access", "user@vintly.co.kr", "ROLE_USER", 7L, 60_000L);
        given(memberFollowService.follow(7L, 2L)).willReturn(new FollowInfo.FollowStatus(true, 13L, 5L));
        given(memberFollowService.unfollow(7L, 2L)).willReturn(new FollowInfo.FollowStatus(false, 12L, 5L));

        mockMvc.perform(post("/api/v1/users/2/follow").header("access", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.following").value(true))
                .andExpect(jsonPath("$.data.followerCount").value(13));

        mockMvc.perform(delete("/api/v1/users/2/follow").header("access", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.following").value(false));
    }
}
