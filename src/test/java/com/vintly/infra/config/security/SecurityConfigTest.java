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
