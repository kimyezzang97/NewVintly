package com.vintly.interfaces.genre;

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
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = GenreController.class)
@Import({SecurityConfig.class, JWTUtil.class})
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "secret=test-secret-key-for-genre-controller-tests-32-bytes",
        "cors.allowed-origins=https://vintly.co.kr,http://localhost:3000"
})
class GenreControllerTest {

    @Autowired private MockMvc mockMvc;

    @MockitoBean private JpaMetamodelMappingContext jpaMetamodelMappingContext;
    @MockitoBean private MemberRepository memberRepository;
    @MockitoBean private StringRedisTemplate stringRedisTemplate;
    @MockitoBean private GenreService genreService;

    @Test
    @DisplayName("GET /api/v1/genres는 비로그인 사용자도 200으로 전체 장르 목록을 조회할 수 있다.")
    void getGenres_allowsAnonymousAccess() throws Exception {
        given(genreService.findAllGenres()).willReturn(List.of(
                new GenreInfo.Item(1L, "아메카지", 1),
                new GenreInfo.Item(5L, "스트리트", 5)
        ));

        mockMvc.perform(get("/api/v1/genres"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data[0].genreId").value(1))
                .andExpect(jsonPath("$.data[0].name").value("아메카지"))
                .andExpect(jsonPath("$.data[1].genreId").value(5))
                .andExpect(jsonPath("$.data[1].name").value("스트리트"));
    }
}
