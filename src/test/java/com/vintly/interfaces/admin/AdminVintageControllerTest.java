package com.vintly.interfaces.admin;

import com.vintly.application.vintage.VintageFacade;
import com.vintly.domain.genre.dto.GenreInfo;
import com.vintly.domain.genre.service.GenreService;
import com.vintly.domain.member.repo.MemberRepository;
import com.vintly.domain.vintage.dto.VintageInfo;
import com.vintly.domain.vintage.entity.Vintage;
import com.vintly.domain.vintage.service.VintageService;
import com.vintly.domain.vintagecomment.service.VintageCommentService;
import com.vintly.domain.vintageimg.service.VintageImgService;
import com.vintly.domain.vintagelike.service.VintageLikeService;
import com.vintly.infra.config.jwt.JWTUtil;
import com.vintly.infra.config.security.SecurityConfig;
import com.vintly.interfaces.vintage.VintageRequest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.mapping.JpaMetamodelMappingContext;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = AdminVintageController.class)
@Import({SecurityConfig.class, JWTUtil.class, AdminControllerAdvice.class})
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "secret=test-secret-key-for-admin-vintage-tests-must-be-32-bytes",
        "cors.allowed-origins=https://vintly.co.kr",
        "kakao.map.js-key=test-kakao-key"
})
class AdminVintageControllerTest {

    @Autowired private MockMvc mockMvc;

    @MockitoBean private JpaMetamodelMappingContext jpaMetamodelMappingContext;
    @MockitoBean private MemberRepository memberRepository;
    @MockitoBean private StringRedisTemplate stringRedisTemplate;
    @MockitoBean private VintageService vintageService;
    @MockitoBean private VintageImgService vintageImgService;
    @MockitoBean private VintageLikeService vintageLikeService;
    @MockitoBean private VintageCommentService vintageCommentService;
    @MockitoBean private GenreService genreService;
    @MockitoBean private VintageFacade vintageFacade;

    @Test
    @DisplayName("빈티지 매장 목록 화면은 검색·필터 페이징 결과와 등록일(yyyy-MM-dd), 페이지네이션을 렌더링한다.")
    @WithMockUser(username = "admin@vintly.co.kr", roles = "ADMIN")
    void listPage_filtersByKeywordAndState() throws Exception {
        // Arrange
        VintageInfo.AdminSummary item = new VintageInfo.AdminSummary(
                1L, "연남 빈티지", "서울특별시", "마포구", "연남동 1-1",
                new BigDecimal("37.566500"), new BigDecimal("126.978000"),
                "https://vintly.co.kr/images/vintage/1.jpg",
                LocalDateTime.of(2026, 12, 20, 14, 30));
        given(vintageService.findAdminVintages(eq("연남"), eq("서울특별시"), eq(null), eq(PageRequest.of(0, 15))))
                .willReturn(new PageImpl<>(List.of(item), PageRequest.of(0, 15), 20));
        given(vintageService.findDistinctStates()).willReturn(List.of("부산광역시", "서울특별시"));
        given(vintageService.countAll()).willReturn(30L);

        // Act & Assert
        mockMvc.perform(get("/admin/vintages")
                        .param("state", "서울특별시")
                        .param("keyword", "연남"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/html"))
                .andExpect(content().string(containsString("연남 빈티지")))
                .andExpect(content().string(containsString("/admin/vintages/1")))
                .andExpect(content().string(containsString("2026-12-20")))
                .andExpect(content().string(containsString("page=1")))
                .andExpect(content().string(not(containsString("해운대 구제"))));
    }

    @Test
    @DisplayName("빈티지 매장 상세 화면은 매장 정보, 이미지, 좋아요 수, 댓글/대댓글 목록을 렌더링한다.")
    @WithMockUser(username = "admin@vintly.co.kr", roles = "ADMIN")
    void detailPage_rendersVintageInfoImagesLikesAndComments() throws Exception {
        // Arrange
        Vintage vintage = Vintage.create("연남 빈티지", "서울특별시", "마포구", "연남동 1-1",
                new BigDecimal("37.566500"), new BigDecimal("126.978000"), 101L, "@yeonnam_vintage");
        ReflectionTestUtils.setField(vintage, "vintageId", 10L);
        ReflectionTestUtils.setField(vintage, "createdAt", LocalDateTime.of(2026, 12, 20, 14, 30));
        ReflectionTestUtils.setField(vintage, "updatedAt", LocalDateTime.of(2026, 12, 25, 10, 0));

        given(vintageService.findBasicInfoById(10L)).willReturn(Optional.of(vintage));
        given(vintageImgService.findImgListByVintageId(10L)).willReturn(List.of(
                new VintageInfo.Image(101L, "https://vintly.co.kr/images/vintage/1.jpg"),
                new VintageInfo.Image(102L, "https://vintly.co.kr/images/vintage/2.jpg")
        ));
        given(genreService.findAllGenres()).willReturn(List.of(
                new GenreInfo.Item(1L, "아메카지", 1),
                new GenreInfo.Item(2L, "워크웨어", 2)
        ));
        given(genreService.findGenresByVintageId(10L)).willReturn(List.of(
                new GenreInfo.Item(2L, "워크웨어", 2)
        ));
        given(vintageLikeService.countLikesByVintageId(10L)).willReturn(42);
        given(genreService.findGenresByVintageId(10L)).willReturn(List.of(
                new GenreInfo.Item(1L, "아메카지", 1),
                new GenreInfo.Item(5L, "스트리트", 5)
        ));
        given(vintageCommentService.findCommentsByVintageId(10L, List.of())).willReturn(List.of(
                new VintageInfo.Comment(201L, 0L, 5L, "빈티지러버", "옷 상태 너무 좋아요!",
                        LocalDateTime.of(2026, 12, 24, 15, 0), false),
                new VintageInfo.Comment(202L, 201L, null, "del_9", "저도 어제 다녀왔어요",
                        LocalDateTime.of(2026, 12, 24, 16, 10), true)
        ));

        // Act & Assert
        mockMvc.perform(get("/admin/vintages/10"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/html"))
                .andExpect(content().string(containsString("연남 빈티지")))
                .andExpect(content().string(containsString("아메카지")))
                .andExpect(content().string(containsString("스트리트")))
                .andExpect(content().string(containsString("@yeonnam_vintage")))
                .andExpect(content().string(containsString("https://www.instagram.com/yeonnam_vintage/")))
                .andExpect(content().string(containsString("42")))
                .andExpect(content().string(containsString("빈티지러버")))
                .andExpect(content().string(containsString("옷 상태 너무 좋아요!")))
                .andExpect(content().string(containsString("저도 어제 다녀왔어요")))
                .andExpect(content().string(containsString("탈퇴회원")))
                .andExpect(content().string(containsString("수정됨")))
                .andExpect(content().string(containsString("/admin/vintages/10/edit")))
                .andExpect(content().string(containsString("/admin/vintages/10/comments/201/delete")))
                .andExpect(content().string(containsString("vintageDetailMap")));
    }

    @Test
    @DisplayName("존재하지 않는 매장 상세 페이지 요청 시 HTML 404 오류 페이지가 렌더링된다.")
    @WithMockUser(username = "admin@vintly.co.kr", roles = "ADMIN")
    void detailPage_notFound_rendersHtml404() throws Exception {
        given(vintageService.findBasicInfoById(999L)).willReturn(Optional.empty());

        mockMvc.perform(get("/admin/vintages/999"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith("text/html"))
                .andExpect(content().string(containsString("해당 빈티지 매장을 찾을 수 없습니다.")));
    }

    @Test
    @DisplayName("관리자가 매장 상세에서 댓글을 삭제하면 deleteByAdmin을 호출하고 상세 페이지로 리다이렉트한다.")
    @WithMockUser(username = "admin@vintly.co.kr", roles = "ADMIN")
    void deleteComment_callsAdminDeleteAndRedirectsToDetail() throws Exception {
        mockMvc.perform(post("/admin/vintages/10/comments/201/delete").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/vintages/10"))
                .andExpect(flash().attributeExists("successMessage"));

        verify(vintageCommentService).deleteByAdmin(10L, 201L);
    }

    @Test
    @DisplayName("CSRF 토큰 없이 댓글 삭제 요청 시 403으로 차단된다.")
    @WithMockUser(username = "admin@vintly.co.kr", roles = "ADMIN")
    void deleteComment_withoutCsrf_returns403() throws Exception {
        mockMvc.perform(post("/admin/vintages/10/comments/201/delete"))
                .andExpect(status().isForbidden());

        verify(vintageCommentService, never()).deleteByAdmin(any(), any());
    }

    @Test
    @DisplayName("새 매장 등록 화면은 주소 검색 버튼, 장르 선택 체크박스, 카카오맵 키 설정을 포함해 렌더링된다.")
    @WithMockUser(username = "admin@vintly.co.kr", roles = "ADMIN")
    void createForm_rendersAddressSearchAndCsrf() throws Exception {
        given(genreService.findAllGenres()).willReturn(List.of(
                new GenreInfo.Item(1L, "아메카지", 1),
                new GenreInfo.Item(2L, "워크웨어", 2)
        ));

        mockMvc.perform(get("/admin/vintages/new"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/html"))
                .andExpect(content().string(containsString("주소 검색")))
                .andExpect(content().string(containsString("name=\"instagram\"")))
                .andExpect(content().string(containsString("name=\"genreIds\"")))
                .andExpect(content().string(containsString("아메카지")))
                .andExpect(content().string(containsString("t1.kakaocdn.net")))
                .andExpect(content().string(not(containsString("t1.daumcdn.net"))))
                .andExpect(content().string(containsString("test-kakao-key")))
                .andExpect(content().string(containsString("name=\"_csrf\"")));
    }

    @Test
    @DisplayName("매장 등록 요청에서 넘어온 쿼리 파라미터로 매장명·인스타그램·장르와 요청 주소 참고 배너가 미리 채워진다.")
    @WithMockUser(username = "admin@vintly.co.kr", roles = "ADMIN")
    void createForm_prefillsFromShopRequestParams() throws Exception {
        given(genreService.findAllGenres()).willReturn(List.of(
                new GenreInfo.Item(1L, "아메카지", 1),
                new GenreInfo.Item(2L, "워크웨어", 2)
        ));

        mockMvc.perform(get("/admin/vintages/new")
                        .param("name", "밀리언아카이브")
                        .param("instagram", "@millionarchive")
                        .param("requestedAddress", "서울 성동구 성수이로 152 2층")
                        .param("genreIds", "1"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("밀리언아카이브")))
                .andExpect(content().string(containsString("@millionarchive")))
                .andExpect(content().string(containsString("서울 성동구 성수이로 152 2층")))
                .andExpect(content().string(containsString("checked=\"checked\"")));
    }

    @Test
    @DisplayName("유효한 매장 정보와 이미지로 등록 POST 시 VintageFacade를 호출하고 목록으로 리다이렉트한다.")
    @WithMockUser(username = "admin@vintly.co.kr", roles = "ADMIN")
    void createVintage_callsFacadeAndRedirects() throws Exception {
        // Arrange
        MockMultipartFile image = new MockMultipartFile("images", "shop.jpg", "image/jpeg", new byte[]{1, 2, 3});

        // Act & Assert
        mockMvc.perform(multipart("/admin/vintages")
                        .file(image)
                        .param("name", "성수 빈티지")
                        .param("state", "서울특별시")
                        .param("district", "성동구")
                        .param("detailAddr", "연무장길 10")
                        .param("lat", "37.544500")
                        .param("lon", "127.056000")
                        .param("instagram", "@seongsu_vintage")
                        .param("genreIds", "1", "2")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/vintages"))
                .andExpect(flash().attributeExists("successMessage"));

        ArgumentCaptor<VintageRequest.CreateVintage> captor = ArgumentCaptor.forClass(VintageRequest.CreateVintage.class);
        verify(vintageFacade).createVintage(captor.capture());
        assertThat(captor.getValue().name()).isEqualTo("성수 빈티지");
        assertThat(captor.getValue().instagram()).isEqualTo("@seongsu_vintage");
        assertThat(captor.getValue().genreIds()).containsExactly(1L, 2L);
        assertThat(captor.getValue().images()).hasSize(1);
    }

    @Test
    @DisplayName("매장 등록 시 이미지가 없으면 파사드를 호출하지 않고 폼 화면에 오류 메시지를 표시한다.")
    @WithMockUser(username = "admin@vintly.co.kr", roles = "ADMIN")
    void createVintage_withoutImage_returnsFormWithError() throws Exception {
        mockMvc.perform(multipart("/admin/vintages")
                        .param("name", "이미지 없는 매장")
                        .param("state", "서울특별시")
                        .param("district", "성동구")
                        .param("detailAddr", "연무장길 10")
                        .param("lat", "37.544500")
                        .param("lon", "127.056000")
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("이미지는 1장 이상")));

        verify(vintageFacade, never()).createVintage(any());
    }

    @Test
    @DisplayName("매장 등록 시 위도가 범위를 벗어나면 검증 오류와 함께 폼 화면을 다시 렌더링한다.")
    @WithMockUser(username = "admin@vintly.co.kr", roles = "ADMIN")
    void createVintage_withInvalidLat_returnsFormWithValidationError() throws Exception {
        MockMultipartFile image = new MockMultipartFile("images", "shop.jpg", "image/jpeg", new byte[]{1, 2, 3});

        mockMvc.perform(multipart("/admin/vintages")
                        .file(image)
                        .param("name", "오류 매장")
                        .param("state", "서울특별시")
                        .param("district", "성동구")
                        .param("detailAddr", "연무장길 10")
                        .param("lat", "999.0")
                        .param("lon", "127.056000")
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("위도는 90 이하이어야 합니다.")));

        verify(vintageFacade, never()).createVintage(any());
    }

    @Test
    @DisplayName("매장 등록 시 장르를 4개 이상 선택하면 검증 오류와 함께 폼 화면을 다시 렌더링한다.")
    @WithMockUser(username = "admin@vintly.co.kr", roles = "ADMIN")
    void createVintage_withOverThreeGenres_returnsFormWithValidationError() throws Exception {
        MockMultipartFile image = new MockMultipartFile("images", "shop.jpg", "image/jpeg", new byte[]{1, 2, 3});
        given(genreService.findAllGenres()).willReturn(List.of(
                new GenreInfo.Item(1L, "아메카지", 1),
                new GenreInfo.Item(2L, "워크웨어", 2),
                new GenreInfo.Item(3L, "밀리터리", 3),
                new GenreInfo.Item(4L, "아웃도어", 4)
        ));

        mockMvc.perform(multipart("/admin/vintages")
                        .file(image)
                        .param("name", "장르 초과 매장")
                        .param("state", "서울특별시")
                        .param("district", "성동구")
                        .param("detailAddr", "연무장길 10")
                        .param("lat", "37.544500")
                        .param("lon", "127.056000")
                        .param("genreIds", "1", "2", "3", "4")
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("장르는 최대 3개까지 선택할 수 있습니다.")));

        verify(vintageFacade, never()).createVintage(any());
    }

    @Test
    @DisplayName("매장 수정 폼은 기존 매장 정보와 기존 이미지 목록(대표 뱃지 포함)을 렌더링한다.")
    @WithMockUser(username = "admin@vintly.co.kr", roles = "ADMIN")
    void editForm_loadsExistingVintageAndImages() throws Exception {
        // Arrange
        Vintage vintage = Vintage.create("기존 매장", "서울특별시", "마포구", "연남동 1-1",
                new BigDecimal("37.566500"), new BigDecimal("126.978000"), 101L, "@existing_shop");
        ReflectionTestUtils.setField(vintage, "vintageId", 10L);
        given(vintageService.findBasicInfoById(10L)).willReturn(Optional.of(vintage));
        given(vintageImgService.findImgListByVintageId(10L)).willReturn(List.of(
                new VintageInfo.Image(101L, "https://vintly.co.kr/images/vintage/1.jpg"),
                new VintageInfo.Image(102L, "https://vintly.co.kr/images/vintage/2.jpg")
        ));
        given(genreService.findAllGenres()).willReturn(List.of(
                new GenreInfo.Item(1L, "아메카지", 1),
                new GenreInfo.Item(2L, "워크웨어", 2)
        ));
        given(genreService.findGenresByVintageId(10L)).willReturn(List.of(
                new GenreInfo.Item(2L, "워크웨어", 2)
        ));

        // Act & Assert
        mockMvc.perform(get("/admin/vintages/10/edit"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("기존 매장")))
                .andExpect(content().string(containsString("@existing_shop")))
                .andExpect(content().string(containsString("https://vintly.co.kr/images/vintage/1.jpg")))
                .andExpect(content().string(containsString("대표")))
                .andExpect(content().string(containsString("name=\"thumbnailImgId\"")))
                .andExpect(content().string(containsString("주소로 좌표 재조회")))
                .andExpect(content().string(containsString("vintageMapPreview")))
                .andExpect(content().string(containsString("매장 삭제")));
    }

    @Test
    @DisplayName("존재하지 않는 매장 수정 폼 요청 시 HTML 404 오류 페이지가 렌더링된다.")
    @WithMockUser(username = "admin@vintly.co.kr", roles = "ADMIN")
    void editForm_notFound_rendersHtml404() throws Exception {
        given(vintageService.findBasicInfoById(999L)).willReturn(Optional.empty());

        mockMvc.perform(get("/admin/vintages/999/edit"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith("text/html"))
                .andExpect(content().string(containsString("해당 빈티지 매장을 찾을 수 없습니다.")));
    }

    @Test
    @DisplayName("매장 수정 POST 시 유지 이미지 ID와 신규 이미지를 VintageFacade.updateVintage에 전달하고 상세 페이지로 리다이렉트한다.")
    @WithMockUser(username = "admin@vintly.co.kr", roles = "ADMIN")
    void updateVintage_callsFacadeAndRedirects() throws Exception {
        // Arrange
        MockMultipartFile newImg = new MockMultipartFile("images", "new.jpg", "image/jpeg", new byte[]{1, 2, 3});

        // Act & Assert
        mockMvc.perform(multipart("/admin/vintages/10")
                        .file(newImg)
                        .param("name", "수정된 매장")
                        .param("state", "서울특별시")
                        .param("district", "마포구")
                        .param("detailAddr", "연남동 9-9")
                        .param("lat", "37.566500")
                        .param("lon", "126.978000")
                        .param("remainImgIdList", "102")
                        .param("thumbnailImgId", "102")
                        .param("instagram", "https://www.instagram.com/updated_shop/")
                        .param("genreIds", "2")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/vintages/10"))
                .andExpect(flash().attributeExists("successMessage"));

        ArgumentCaptor<VintageRequest.UpdateVintage> captor = ArgumentCaptor.forClass(VintageRequest.UpdateVintage.class);
        verify(vintageFacade).updateVintage(eq(10L), captor.capture());
        assertThat(captor.getValue().name()).isEqualTo("수정된 매장");
        assertThat(captor.getValue().remainImgIdList()).containsExactly(102L);
        assertThat(captor.getValue().thumbnailImgId()).isEqualTo(102L);
        assertThat(captor.getValue().instagram()).isEqualTo("https://www.instagram.com/updated_shop/");
        assertThat(captor.getValue().genreIds()).containsExactly(2L);
        assertThat(captor.getValue().imgList()).hasSize(1);
    }

    @Test
    @DisplayName("매장 수정 시 유지 이미지와 신규 이미지가 모두 0장이면 파사드를 호출하지 않고 오류 메시지를 표시한다.")
    @WithMockUser(username = "admin@vintly.co.kr", roles = "ADMIN")
    void updateVintage_withZeroImages_returnsFormWithError() throws Exception {
        Vintage vintage = Vintage.create("기존 매장", "서울특별시", "마포구", "연남동 1-1",
                new BigDecimal("37.566500"), new BigDecimal("126.978000"), 101L, "@existing_shop");
        ReflectionTestUtils.setField(vintage, "vintageId", 10L);
        given(vintageService.findBasicInfoById(10L)).willReturn(Optional.of(vintage));
        given(vintageImgService.findImgListByVintageId(10L)).willReturn(List.of(
                new VintageInfo.Image(101L, "https://vintly.co.kr/images/vintage/1.jpg")
        ));

        mockMvc.perform(multipart("/admin/vintages/10")
                        .param("name", "수정된 매장")
                        .param("state", "서울특별시")
                        .param("district", "마포구")
                        .param("detailAddr", "연남동 9-9")
                        .param("lat", "37.566500")
                        .param("lon", "126.978000")
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("최소 1장")));

        verify(vintageFacade, never()).updateVintage(any(), any());
    }

    @Test
    @DisplayName("매장 수정 중 이미지 개수 초과 등 IllegalArgumentException이 발생하면 오류 메시지와 함께 수정 폼을 유지한다.")
    @WithMockUser(username = "admin@vintly.co.kr", roles = "ADMIN")
    void updateVintage_illegalArgument_returnsFormWithError() throws Exception {
        // Arrange
        Vintage vintage = Vintage.create("기존 매장", "서울특별시", "마포구", "연남동 1-1",
                new BigDecimal("37.566500"), new BigDecimal("126.978000"), 101L, "@existing_shop");
        ReflectionTestUtils.setField(vintage, "vintageId", 10L);
        willThrow(new IllegalArgumentException("이미지는 최대 10장까지 업로드 가능합니다."))
                .given(vintageFacade).updateVintage(eq(10L), any());
        given(vintageService.findBasicInfoById(10L)).willReturn(Optional.of(vintage));
        given(vintageImgService.findImgListByVintageId(10L)).willReturn(List.of(
                new VintageInfo.Image(101L, "https://vintly.co.kr/images/vintage/1.jpg")
        ));

        // Act & Assert
        mockMvc.perform(multipart("/admin/vintages/10")
                        .param("name", "수정된 매장")
                        .param("state", "서울특별시")
                        .param("district", "마포구")
                        .param("detailAddr", "연남동 9-9")
                        .param("lat", "37.566500")
                        .param("lon", "126.978000")
                        .param("remainImgIdList", "101")
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("이미지는 최대 10장까지 업로드 가능합니다.")));
    }

    @Test
    @DisplayName("매장 삭제 POST는 CSRF 토큰과 함께 VintageFacade.deleteVintage를 호출하고 목록으로 리다이렉트한다.")
    @WithMockUser(username = "admin@vintly.co.kr", roles = "ADMIN")
    void deleteVintage_callsFacadeAndRedirects() throws Exception {
        mockMvc.perform(post("/admin/vintages/10/delete").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/vintages"))
                .andExpect(flash().attributeExists("successMessage"));

        verify(vintageFacade).deleteVintage(10L);
    }

    @Test
    @DisplayName("CSRF 토큰 없이 매장 삭제 POST 요청 시 403으로 차단된다.")
    @WithMockUser(username = "admin@vintly.co.kr", roles = "ADMIN")
    void deleteVintage_withoutCsrf_returns403() throws Exception {
        mockMvc.perform(post("/admin/vintages/10/delete"))
                .andExpect(status().isForbidden());

        verify(vintageFacade, never()).deleteVintage(any());
    }
}
