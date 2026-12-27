package com.vintly.infra.config.security;

import com.vintly.domain.member.repo.MemberRepository;
import com.vintly.infra.config.jwt.JWTUtil;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.mapping.JpaMetamodelMappingContext;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.*;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * SecurityConfig 인가(빈티지 매장 CUD 관리자 제한) 및 CORS 정책(화이트리스트, PATCH 허용) 검증.
 */
@WebMvcTest(controllers = SecurityConfigTest.StubVintageController.class)
@Import({SecurityConfig.class, JWTUtil.class, SecurityConfigTest.StubVintageController.class})
@TestPropertySource(properties = {
        "secret=test-secret-key-for-security-config-tests-must-be-32-bytes",
        "cors.allowed-origins=https://vintly.co.kr,http://localhost:3000"
})
class SecurityConfigTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JWTUtil jwtUtil;

    @MockitoBean
    private JpaMetamodelMappingContext jpaMetamodelMappingContext;

    @MockitoBean
    private MemberRepository memberRepository;

    @MockitoBean
    private StringRedisTemplate stringRedisTemplate;

    @RestController
    static class StubVintageController {
        @GetMapping("/api/v1/vintages")
        String listVintages() { return "ok"; }

        @GetMapping("/api/v1/vintages/search")
        String searchVintages() { return "ok"; }

        @GetMapping("/api/v1/vintages/{id}")
        String getVintage(@PathVariable Long id) { return "ok"; }

        @GetMapping("/api/v1/boards")
        String listBoards() { return "ok"; }

        @GetMapping("/api/v1/boards/{id}")
        String getBoard(@PathVariable Long id) { return "ok"; }

        @GetMapping("/api/v1/youtube-links")
        String listYoutubeLinks() { return "ok"; }

        @GetMapping("/api/v1/members/me")
        String getMe() { return "ok"; }

        @GetMapping("/api/v1/blocks")
        String getBlocks() { return "ok"; }

        @PostMapping("/api/v1/vintages")
        String createVintage() { return "ok"; }

        @PatchMapping("/api/v1/vintages/{id}")
        String updateVintage(@PathVariable Long id) { return "ok"; }

        @DeleteMapping("/api/v1/vintages/{id}")
        String deleteVintage(@PathVariable Long id) { return "ok"; }

        @PostMapping("/api/v1/vintages/{id}/likes")
        String likeVintage(@PathVariable Long id) { return "ok"; }

        @PostMapping("/api/v1/vintages/{id}/comments")
        String commentVintage(@PathVariable Long id) { return "ok"; }
    }

    @Test
    @DisplayName("비로그인 사용자도 공개 조회 API(매장·게시글·유튜브)는 200으로 열람할 수 있고, 개인화/쓰기 API는 401로 차단된다.")
    void anonymousCanReadPublicEndpointsButNotProtectedEndpoints() throws Exception {
        // Act & Assert — 공개 조회 허용
        mockMvc.perform(get("/api/v1/vintages")).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/vintages/search")).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/vintages/1")).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/boards")).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/boards/1")).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/youtube-links")).andExpect(status().isOk());

        // Act & Assert — 개인화 조회 및 쓰기 차단
        mockMvc.perform(get("/api/v1/members/me")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/blocks")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/vintages/1/likes")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/vintages/1/comments")).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("일반 사용자(ROLE_USER)는 빈티지 매장 등록·수정·삭제 요청 시 403을 받는다.")
    void userCannotMutateVintages() throws Exception {
        // Arrange
        String userToken = jwtUtil.createJwt("access", "user@test.com", "ROLE_USER", 1L, 60_000L);

        // Act & Assert
        mockMvc.perform(post("/api/v1/vintages").header("access", userToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/v1/vintages/1").header("access", userToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/v1/vintages/1").header("access", userToken))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("관리자(ROLE_ADMIN)는 빈티지 매장 등록·수정·삭제 요청이 허용된다.")
    void adminCanMutateVintages() throws Exception {
        // Arrange
        String adminToken = jwtUtil.createJwt("access", "admin@test.com", "ROLE_ADMIN", 99L, 60_000L);

        // Act & Assert
        mockMvc.perform(post("/api/v1/vintages").header("access", adminToken))
                .andExpect(status().isOk());
        mockMvc.perform(patch("/api/v1/vintages/1").header("access", adminToken))
                .andExpect(status().isOk());
        mockMvc.perform(delete("/api/v1/vintages/1").header("access", adminToken))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("일반 사용자(ROLE_USER)도 빈티지 매장 하위 좋아요와 댓글 작성은 계속 허용된다.")
    void userCanStillLikeAndCommentOnVintages() throws Exception {
        // Arrange
        String userToken = jwtUtil.createJwt("access", "user@test.com", "ROLE_USER", 1L, 60_000L);

        // Act & Assert
        mockMvc.perform(post("/api/v1/vintages/1/likes").header("access", userToken))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/vintages/1/comments").header("access", userToken))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("허용된 Origin의 PATCH 프리플라이트 요청은 통과하고, 미허용 Origin은 거부된다.")
    void corsAllowsConfiguredOriginWithPatchAndRejectsUnknownOrigin() throws Exception {
        // Arrange & Act & Assert - 허용된 Origin + PATCH
        mockMvc.perform(options("/api/v1/vintages/1")
                        .header(HttpHeaders.ORIGIN, "https://vintly.co.kr")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "PATCH"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "https://vintly.co.kr"))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS, org.hamcrest.Matchers.containsString("PATCH")));

        // Act & Assert - 신뢰하지 않는 외부 Origin 거부
        mockMvc.perform(options("/api/v1/auth/reissue")
                        .header(HttpHeaders.ORIGIN, "https://evil.example.com")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
    }
}
