package com.vintly.interfaces.validation;

import com.vintly.application.board.BoardFacade;
import com.vintly.application.member.MemberFacade;
import com.vintly.application.vintage.VintageFacade;
import com.vintly.domain.member.Use;
import com.vintly.domain.member.entity.Member;
import com.vintly.domain.member.service.CustomUserDetails;
import com.vintly.domain.member.service.MemberService;
import com.vintly.domain.vintage.service.VintageService;
import com.vintly.domain.vintagecomment.service.VintageCommentService;
import com.vintly.interfaces.board.BoardController;
import com.vintly.interfaces.member.MemberController;
import com.vintly.interfaces.presentation.GlobalExceptionHandler;
import com.vintly.interfaces.vintage.VintageController;
import com.vintly.interfaces.vintagecomment.VintageCommentController;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.mapping.JpaMetamodelMappingContext;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {
        MemberController.class,
        BoardController.class,
        VintageController.class,
        VintageCommentController.class
})
@Import(GlobalExceptionHandler.class)
@AutoConfigureMockMvc(addFilters = false)
@ActiveProfiles("test")
class ControllerValidationTest {

    @Autowired private MockMvc mockMvc;

    @MockitoBean private JpaMetamodelMappingContext jpaMetamodelMappingContext;
    @MockitoBean private MemberService memberService;
    @MockitoBean private MemberFacade memberFacade;
    @MockitoBean private BoardFacade boardFacade;
    @MockitoBean private VintageService vintageService;
    @MockitoBean private VintageFacade vintageFacade;
    @MockitoBean private VintageCommentService vintageCommentService;

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("MemberController 회원가입 시 닉네임이 비어있으면 커스텀 검증 메시지를 반환한다 (HV000151 미발생).")
    void memberJoin_returnsCustomValidationMessage() throws Exception {
        mockMvc.perform(post("/api/v1/members/join")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "nickname": "",
                                  "email": "user@test.com",
                                  "password": "Password1!"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.msg").value(org.hamcrest.Matchers.not("규칙을 지켜 확인해주세요.")));

        verify(memberFacade, never()).joinMember(any());
    }

    @Test
    @DisplayName("MemberController 닉네임 변경 시 빈 닉네임이면 커스텀 검증 메시지를 반환한다.")
    void memberChangeNickname_returnsCustomValidationMessage() throws Exception {
        mockMvc.perform(patch("/api/v1/members/me/nickname")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "nickname": "" }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.msg").value(org.hamcrest.Matchers.not("규칙을 지켜 확인해주세요.")));
    }

    @Test
    @DisplayName("BoardController 게시글 생성 시 제목이 비어있으면 커스텀 검증 메시지를 반환한다.")
    void boardCreate_returnsCustomValidationMessage() throws Exception {
        mockMvc.perform(multipart("/api/v1/boards")
                        .param("title", "")
                        .param("content", "본문"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.msg").value("제목을 입력해주세요."));

        verify(boardFacade, never()).createBoard(any());
    }

    @Test
    @DisplayName("VintageController 매장 등록 시 위도가 범위를 벗어나면 400 검증 실패를 반환하고 파사드를 호출하지 않는다.")
    void vintageCreate_validatesLatRange() throws Exception {
        MockMultipartFile image = new MockMultipartFile("images", "shop.jpg", "image/jpeg", new byte[]{1, 2, 3});

        mockMvc.perform(multipart("/api/v1/vintages")
                        .file(image)
                        .param("name", "테스트 매장")
                        .param("state", "서울")
                        .param("district", "마포구")
                        .param("detailAddr", "연남동")
                        .param("lat", "999.0")
                        .param("lon", "127.0"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.msg").value("위도는 90 이하이어야 합니다."));

        verify(vintageFacade, never()).createVintage(any());
    }

    @Test
    @DisplayName("VintageController 매장 수정 시 새 이미지(imgList) 없이도 검증을 통과하고 잘못된 경도는 차단한다.")
    void vintageUpdate_allowsEmptyImgListAndRejectsInvalidLon() throws Exception {
        mockMvc.perform(multipart("/api/v1/vintages/1")
                        .with(req -> {
                            req.setMethod("PATCH");
                            return req;
                        })
                        .param("name", "수정 매장"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        verify(vintageFacade).updateVintage(eq(1L), any());

        mockMvc.perform(multipart("/api/v1/vintages/1")
                        .with(req -> {
                            req.setMethod("PATCH");
                            return req;
                        })
                        .param("lon", "300.0"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.msg").value("경도는 180 이하이어야 합니다."));
    }

    @Test
    @DisplayName("VintageCommentController 댓글 등록 시 빈 댓글은 400으로 차단되고 vintageId 본문 필드 없이도 정상 등록된다.")
    void vintageCommentCreate_validatesContentAndDoesNotRequireBodyVintageId() throws Exception {
        authenticate(10L, "user@test.com");
        given(vintageCommentService.create(1L, 10L, 0L, "좋은 매장!")).willReturn(55L);

        // 빈 댓글 → 400 차단
        mockMvc.perform(post("/api/v1/vintages/1/comments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "parentCommentId": 0, "comment": "   " }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.msg").value("댓글을 입력해주세요."));

        // 정상 댓글 (본문 vintageId 생략) → 200 성공
        mockMvc.perform(post("/api/v1/vintages/1/comments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "parentCommentId": 0, "comment": "좋은 매장!" }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.commentId").value(55));
    }

    @Test
    @DisplayName("VintageCommentController 댓글 수정 시 빈 내용은 400으로 차단되고 commentId 본문 필드 없이도 정상 수정된다.")
    void vintageCommentUpdate_validatesContentAndDoesNotRequireBodyCommentId() throws Exception {
        authenticate(10L, "user@test.com");

        mockMvc.perform(put("/api/v1/vintages/1/comments/55")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "comment": "" }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value(400))
                .andExpect(jsonPath("$.msg").value("수정할 내용을 입력해주세요."));

        mockMvc.perform(put("/api/v1/vintages/1/comments/55")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "comment": "수정 내용" }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        verify(vintageCommentService).update(1L, 55L, 10L, "수정 내용");
    }

    @Test
    @DisplayName("VintageController 지역 검색은 state만 보내고 district를 생략해도 정상 동작한다.")
    void vintageSearchByLocation_allowsOptionalParams() throws Exception {
        given(vintageService.findByLocation("서울특별시", null)).willReturn(List.of());

        mockMvc.perform(get("/api/v1/vintages/search")
                        .param("state", "서울특별시"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        verify(vintageService).findByLocation("서울특별시", null);
    }

    @Test
    @DisplayName("BoardController 목록 조회는 음수 page와 과도한 size를 안전한 범위(page>=0, 1<=size<=100)로 보정한다.")
    void boardList_clampsPaginationParams() throws Exception {
        given(boardFacade.getBoardList(eq(null), any(Pageable.class))).willReturn(Page.empty());

        mockMvc.perform(get("/api/v1/boards")
                        .param("page", "-3")
                        .param("size", "9999"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(boardFacade).getBoardList(eq(null), captor.capture());
        assertThat(captor.getValue().getPageNumber()).isEqualTo(0);
        assertThat(captor.getValue().getPageSize()).isEqualTo(100);
    }

    @Test
    @DisplayName("비밀번호 변경 및 회원 탈퇴 시 refresh 쿠키 만료 헤더(Max-Age=0)가 함께 반환된다.")
    void memberPasswordChangeAndWithdraw_expireRefreshCookie() throws Exception {
        authenticate(10L, "user@test.com");

        mockMvc.perform(patch("/api/v1/members/me/password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "currentPassword": "OldPassword1!", "newPassword": "NewPassword1!" }
                                """))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, org.hamcrest.Matchers.containsString("Max-Age=0")));

        verify(memberFacade).changePassword("user@test.com", "OldPassword1!", "NewPassword1!");

        mockMvc.perform(delete("/api/v1/members/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "password": "NewPassword1!" }
                                """))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, org.hamcrest.Matchers.containsString("Max-Age=0")));

        verify(memberFacade).withdrawMember("user@test.com", "NewPassword1!");
    }

    @Test
    @DisplayName("ROLE_ADMIN이 게시글 삭제 요청 시 deleteBoardByAdmin이 호출된다.")
    void boardDelete_callsAdminDeletionWhenRoleAdmin() throws Exception {
        Member admin = new Member(1L, "admin@test.com", "pw", "admin", null, "ROLE_ADMIN", Use.Y, null, null);
        CustomUserDetails principal = new CustomUserDetails(admin);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));

        mockMvc.perform(delete("/api/v1/boards/10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        verify(boardFacade).deleteBoardByAdmin(10L);
        verify(boardFacade, never()).deleteBoard(10L);
    }

    private void authenticate(Long memberId, String email) {
        Member member = new Member(memberId, email, "pw", "nick", "123456", "ROLE_USER", Use.Y, null, null);
        CustomUserDetails principal = new CustomUserDetails(member);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }
}
