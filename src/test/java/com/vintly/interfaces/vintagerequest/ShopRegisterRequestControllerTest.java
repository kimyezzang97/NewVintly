package com.vintly.interfaces.vintagerequest;

import com.vintly.domain.member.repo.MemberRepository;
import com.vintly.domain.vintagerequest.service.VintageRegisterRequestService;
import com.vintly.infra.config.jwt.JWTUtil;
import com.vintly.infra.config.security.SecurityConfig;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.mapping.JpaMetamodelMappingContext;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = ShopRegisterRequestController.class)
@Import({SecurityConfig.class, JWTUtil.class})
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "secret=test-secret-key-for-shop-request-tests-must-be-32-bytes",
        "cors.allowed-origins=https://vintly.co.kr,http://localhost:3000"
})
class ShopRegisterRequestControllerTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JWTUtil jwtUtil;

    @MockitoBean private JpaMetamodelMappingContext jpaMetamodelMappingContext;
    @MockitoBean private MemberRepository memberRepository;
    @MockitoBean private StringRedisTemplate stringRedisTemplate;
    @MockitoBean private VintageRegisterRequestService requestService;

    @Test
    @DisplayName("비로그인 상태에서 매장 등록 요청 API 호출 시 401을 반환한다.")
    void createRequest_unauthenticated_returns401() throws Exception {
        mockMvc.perform(post("/api/v1/vintage-requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "shopName": "성수 빈티지",
                                  "address": "서울 성동구 성수이로 152",
                                  "instagram": "@seongsu_vintage",
                                  "ownerName": "홍길동",
                                  "contact": "010-1234-5678",
                                  "privacyAgreed": true
                                }
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value(401));

        verify(requestService, never()).create(anyLong(), anyString(), anyString(), anyString(), anyString(), anyString(), anyBoolean());
    }

    @Test
    @DisplayName("로그인 사용자가 유효한 매장 등록 요청을 보내면 200과 requestId를 반환한다.")
    void createRequest_authenticated_returns200() throws Exception {
        // Arrange
        String token = jwtUtil.createJwt("access", "user@vintly.co.kr", "ROLE_USER", 7L, 60_000L);
        given(requestService.create(
                eq(7L),
                eq("성수 빈티지"),
                eq("서울 성동구 성수이로 152"),
                eq("@seongsu_vintage"),
                eq("홍길동"),
                eq("010-1234-5678"),
                eq(true)
        )).willReturn(55L);

        // Act & Assert
        mockMvc.perform(post("/api/v1/vintage-requests")
                        .header("access", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "shopName": "성수 빈티지",
                                  "address": "서울 성동구 성수이로 152",
                                  "instagram": "@seongsu_vintage",
                                  "ownerName": "홍길동",
                                  "contact": "010-1234-5678",
                                  "privacyAgreed": true
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.requestId").value(55));
    }

    @Test
    @DisplayName("개인정보 수집·이용 동의가 false이면 검증 실패(code=400)를 반환한다.")
    void createRequest_withoutPrivacyAgreement_returns400() throws Exception {
        // Arrange
        String token = jwtUtil.createJwt("access", "user@vintly.co.kr", "ROLE_USER", 7L, 60_000L);

        // Act & Assert
        mockMvc.perform(post("/api/v1/vintage-requests")
                        .header("access", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "shopName": "성수 빈티지",
                                  "address": "서울 성동구 성수이로 152",
                                  "ownerName": "홍길동",
                                  "contact": "010-1234-5678",
                                  "privacyAgreed": false
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value(400));

        verify(requestService, never()).create(anyLong(), anyString(), anyString(), anyString(), anyString(), anyString(), anyBoolean());
    }
}
