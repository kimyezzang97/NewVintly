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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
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
        MockMultipartFile shopImg = new MockMultipartFile("images", "shop.jpg", "image/jpeg", new byte[]{1, 2, 3});

        mockMvc.perform(multipart("/api/v1/vintage-requests")
                        .file(shopImg)
                        .param("shopName", "라이저버브")
                        .param("address", "서울 마포구 월드컵로11길 44 1층")
                        .param("instagram", "@riseabove_kr")
                        .param("ownerName", "홍길동")
                        .param("contact", "010-1234-5678")
                        .param("privacyAgreed", "true"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value(401));

        verify(requestService, never()).create(anyLong(), anyString(), anyString(), any(), anyString(), anyString(), anyBoolean(), any(), any(), any());
    }

    @Test
    @DisplayName("로그인 사용자가 매장 사진, 선택 소유 확인 사진, 선택 장르로 요청하면 200과 requestId를 반환한다.")
    void createRequest_authenticatedWithPhotos_returns200() throws Exception {
        // Arrange
        String token = jwtUtil.createJwt("access", "user@vintly.co.kr", "ROLE_USER", 7L, 60_000L);
        MockMultipartFile shopImg = new MockMultipartFile("images", "shop.jpg", "image/jpeg", new byte[]{1, 2, 3});
        MockMultipartFile proofImg = new MockMultipartFile("ownershipProofImage", "proof.jpg", "image/jpeg", new byte[]{4, 5, 6});

        given(requestService.create(
                eq(7L),
                eq("라이저버브"),
                eq("서울 마포구 월드컵로11길 44 1층"),
                eq("@riseabove_kr"),
                eq("홍길동"),
                eq("010-1234-5678"),
                eq(true),
                anyList(),
                any(),
                eq(List.of(1L, 3L))
        )).willReturn(55L);

        // Act & Assert
        mockMvc.perform(multipart("/api/v1/vintage-requests")
                        .file(shopImg)
                        .file(proofImg)
                        .header("access", token)
                        .param("shopName", "라이저버브")
                        .param("address", "서울 마포구 월드컵로11길 44 1층")
                        .param("instagram", "@riseabove_kr")
                        .param("ownerName", "홍길동")
                        .param("contact", "010-1234-5678")
                        .param("privacyAgreed", "true")
                        .param("genreIds", "1", "3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.requestId").value(55));
    }

    @Test
    @DisplayName("대표 소유 확인 사진 없이 매장 사진만으로도 200으로 접수된다.")
    void createRequest_withoutOwnershipProof_returns200() throws Exception {
        String token = jwtUtil.createJwt("access", "user@vintly.co.kr", "ROLE_USER", 7L, 60_000L);
        MockMultipartFile shopImg = new MockMultipartFile("images", "shop.jpg", "image/jpeg", new byte[]{1, 2, 3});

        given(requestService.create(
                eq(7L),
                eq("라이저버브"),
                eq("서울 마포구 월드컵로11길 44 1층"),
                isNull(),
                eq("홍길동"),
                eq("010-1234-5678"),
                eq(true),
                anyList(),
                isNull(),
                isNull()
        )).willReturn(56L);

        mockMvc.perform(multipart("/api/v1/vintage-requests")
                        .file(shopImg)
                        .header("access", token)
                        .param("shopName", "라이저버브")
                        .param("address", "서울 마포구 월드컵로11길 44 1층")
                        .param("ownerName", "홍길동")
                        .param("contact", "010-1234-5678")
                        .param("privacyAgreed", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.requestId").value(56));
    }

    @Test
    @DisplayName("매장 사진이 없거나 개인정보 동의가 false이면 검증 실패(code=400)를 반환한다.")
    void createRequest_missingImagesOrPrivacy_returns400() throws Exception {
        String token = jwtUtil.createJwt("access", "user@vintly.co.kr", "ROLE_USER", 7L, 60_000L);

        mockMvc.perform(multipart("/api/v1/vintage-requests")
                        .header("access", token)
                        .param("shopName", "라이저버브")
                        .param("address", "서울 마포구")
                        .param("ownerName", "홍길동")
                        .param("contact", "010-1234-5678")
                        .param("privacyAgreed", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value(400));

        MockMultipartFile shopImg = new MockMultipartFile("images", "shop.jpg", "image/jpeg", new byte[]{1, 2, 3});
        mockMvc.perform(multipart("/api/v1/vintage-requests")
                        .file(shopImg)
                        .header("access", token)
                        .param("shopName", "라이저버브")
                        .param("address", "서울 마포구")
                        .param("ownerName", "홍길동")
                        .param("contact", "010-1234-5678")
                        .param("privacyAgreed", "false"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value(400));

        mockMvc.perform(multipart("/api/v1/vintage-requests")
                        .file(shopImg)
                        .header("access", token)
                        .param("shopName", "라이저버브")
                        .param("address", "서울 마포구")
                        .param("ownerName", "홍길동")
                        .param("contact", "010-1234-5678")
                        .param("privacyAgreed", "true")
                        .param("genreIds", "1", "2", "3", "4"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value(400));

        verify(requestService, never()).create(anyLong(), anyString(), anyString(), any(), anyString(), anyString(), anyBoolean(), any(), any(), any());
    }
}
