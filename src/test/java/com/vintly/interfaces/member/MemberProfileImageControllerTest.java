package com.vintly.interfaces.member;

import com.vintly.application.member.MemberFacade;
import com.vintly.domain.member.Use;
import com.vintly.domain.member.entity.Member;
import com.vintly.domain.member.repo.MemberRepository;
import com.vintly.domain.member.service.MemberService;
import com.vintly.infra.config.jwt.JWTUtil;
import com.vintly.infra.config.security.SecurityConfig;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.mapping.JpaMetamodelMappingContext;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = MemberController.class)
@Import({SecurityConfig.class, JWTUtil.class})
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "secret=test-secret-key-for-member-profile-tests-must-be-32-bytes",
        "cors.allowed-origins=https://vintly.co.kr,http://localhost:3000"
})
class MemberProfileImageControllerTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JWTUtil jwtUtil;

    @MockitoBean private JpaMetamodelMappingContext jpaMetamodelMappingContext;
    @MockitoBean private MemberRepository memberRepository;
    @MockitoBean private StringRedisTemplate stringRedisTemplate;
    @MockitoBean private MemberService memberService;
    @MockitoBean private MemberFacade memberFacade;

    @Test
    @DisplayName("GET /api/v1/members/me는 프로필 이미지 URL을 함께 반환한다.")
    void getMe_includesProfileImgPath() throws Exception {
        String token = jwtUtil.createJwt("access", "user@vintly.co.kr", "ROLE_USER", 7L, 60_000L);
        Member member = new Member(7L, "user@vintly.co.kr", "pw", "빈티지러버", null, "ROLE_USER", Use.Y, null, null);
        member.updateProfileImgPath("https://vintly.co.kr/images/profile/avatar.jpg");
        given(memberService.findByEmail("user@vintly.co.kr")).willReturn(Optional.of(member));

        mockMvc.perform(get("/api/v1/members/me").header("access", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.profileImgPath").value("https://vintly.co.kr/images/profile/avatar.jpg"));
    }

    @Test
    @DisplayName("PATCH /api/v1/members/me/profile-image는 인증된 회원의 프로필 사진을 변경한다.")
    void updateProfileImage_authenticated_returns200() throws Exception {
        String token = jwtUtil.createJwt("access", "user@vintly.co.kr", "ROLE_USER", 7L, 60_000L);
        MockMultipartFile image = new MockMultipartFile("image", "avatar.jpg", "image/jpeg", new byte[]{1, 2, 3});
        given(memberFacade.updateProfileImage(eq("user@vintly.co.kr"), any()))
                .willReturn("https://vintly.co.kr/images/profile/new.jpg");

        mockMvc.perform(multipart(HttpMethod.PATCH, "/api/v1/members/me/profile-image")
                        .file(image)
                        .header("access", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.profileImgPath").value("https://vintly.co.kr/images/profile/new.jpg"));
    }

    @Test
    @DisplayName("DELETE /api/v1/members/me/profile-image는 인증된 회원의 프로필 사진을 삭제한다.")
    void deleteProfileImage_authenticated_returns200() throws Exception {
        String token = jwtUtil.createJwt("access", "user@vintly.co.kr", "ROLE_USER", 7L, 60_000L);

        mockMvc.perform(delete("/api/v1/members/me/profile-image").header("access", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.profileImgPath").isEmpty());

        verify(memberFacade).deleteProfileImage("user@vintly.co.kr");
    }

    @Test
    @DisplayName("비로그인 상태에서 프로필 사진 변경/삭제 API 호출 시 401을 반환한다.")
    void profileImageEndpoints_unauthenticated_returns401() throws Exception {
        MockMultipartFile image = new MockMultipartFile("image", "avatar.jpg", "image/jpeg", new byte[]{1, 2, 3});

        mockMvc.perform(multipart(HttpMethod.PATCH, "/api/v1/members/me/profile-image").file(image))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(delete("/api/v1/members/me/profile-image"))
                .andExpect(status().isUnauthorized());
    }
}
