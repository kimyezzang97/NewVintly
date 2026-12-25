package com.vintly.interfaces.admin;

import com.vintly.application.board.BoardFacade;
import com.vintly.domain.board.dto.BoardInfo;
import com.vintly.domain.board.entity.Board;
import com.vintly.domain.board.service.BoardCommentService;
import com.vintly.domain.board.service.BoardImgService;
import com.vintly.domain.board.service.BoardLikeService;
import com.vintly.domain.board.service.BoardService;
import com.vintly.domain.member.Use;
import com.vintly.domain.member.entity.Member;
import com.vintly.domain.member.repo.MemberRepository;
import com.vintly.infra.config.jwt.JWTUtil;
import com.vintly.infra.config.security.SecurityConfig;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.mapping.JpaMetamodelMappingContext;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = AdminBoardController.class)
@Import({SecurityConfig.class, JWTUtil.class, AdminControllerAdvice.class})
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "secret=test-secret-key-for-admin-board-tests-must-be-32-bytes",
        "cors.allowed-origins=https://vintly.co.kr"
})
class AdminBoardControllerTest {

    @Autowired private MockMvc mockMvc;

    @MockitoBean private JpaMetamodelMappingContext jpaMetamodelMappingContext;
    @MockitoBean private MemberRepository memberRepository;
    @MockitoBean private StringRedisTemplate stringRedisTemplate;
    @MockitoBean private BoardService boardService;
    @MockitoBean private BoardImgService boardImgService;
    @MockitoBean private BoardLikeService boardLikeService;
    @MockitoBean private BoardCommentService boardCommentService;
    @MockitoBean private BoardFacade boardFacade;

    @Test
    @DisplayName("게시판 목록 화면은 검색어와 페이징으로 게시글 목록을 렌더링한다.")
    @WithMockUser(username = "admin@vintly.co.kr", roles = "ADMIN")
    void list_rendersBoardsWithSearch() throws Exception {
        BoardInfo.BoardSummary summary = new BoardInfo.BoardSummary(
                7L, 2L, "빈티지매니아", "리바이스 501 구별법", 120, 15L, 4L,
                "https://vintly.co.kr/images/board/1.jpg",
                LocalDateTime.of(2026, 12, 24, 10, 0),
                LocalDateTime.of(2026, 12, 24, 10, 0));

        given(boardService.getBoardList(eq("리바이스"), any(), eq(List.of())))
                .willReturn(new PageImpl<>(List.of(summary), PageRequest.of(0, 15), 1));

        mockMvc.perform(get("/admin/boards").param("keyword", "리바이스"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/html"))
                .andExpect(content().string(containsString("리바이스 501 구별법")))
                .andExpect(content().string(containsString("빈티지매니아")))
                .andExpect(content().string(containsString("/admin/boards/7")));
    }

    @Test
    @DisplayName("게시글 상세 화면은 본문, 이미지, 좋아요 수, 댓글·대댓글 및 삭제 버튼을 렌더링한다.")
    @WithMockUser(username = "admin@vintly.co.kr", roles = "ADMIN")
    void detail_rendersBoardImagesLikesAndComments() throws Exception {
        Member writer = new Member(2L, "w@test.com", "pw", "작성자닉", null, "ROLE_USER", Use.Y, null, null);
        Board board = Board.create(writer, "빈티지 코디 공유", "오늘 산 자켓입니다!");
        ReflectionTestUtils.setField(board, "boardId", 7L);
        ReflectionTestUtils.setField(board, "viewCount", 88);
        ReflectionTestUtils.setField(board, "createdAt", LocalDateTime.of(2026, 12, 24, 10, 0));
        ReflectionTestUtils.setField(board, "updatedAt", LocalDateTime.of(2026, 12, 24, 10, 0));

        given(boardService.findById(7L)).willReturn(Optional.of(board));
        given(boardImgService.findImgListByBoardId(7L)).willReturn(List.of(
                new BoardInfo.BoardImgInfo(1L, "https://vintly.co.kr/images/board/1.jpg", 1)
        ));
        given(boardLikeService.countLikesByBoardId(7L)).willReturn(21);
        given(boardCommentService.findCommentsByBoardId(7L, List.of())).willReturn(List.of(
                new BoardInfo.Comment(100L, 0L, 3L, "댓글작성자", "멋지네요!",
                        LocalDateTime.of(2026, 12, 24, 11, 0), false),
                new BoardInfo.Comment(101L, 100L, null, "del_9", "감사합니다",
                        LocalDateTime.of(2026, 12, 24, 11, 30), true)
        ));

        mockMvc.perform(get("/admin/boards/7"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/html"))
                .andExpect(content().string(containsString("빈티지 코디 공유")))
                .andExpect(content().string(containsString("오늘 산 자켓입니다!")))
                .andExpect(content().string(containsString("21")))
                .andExpect(content().string(containsString("멋지네요!")))
                .andExpect(content().string(containsString("감사합니다")))
                .andExpect(content().string(containsString("탈퇴회원")))
                .andExpect(content().string(containsString("/admin/boards/7/comments/100/delete")));
    }

    @Test
    @DisplayName("존재하지 않는 게시글 상세 요청 시 HTML 404 오류 페이지가 렌더링된다.")
    @WithMockUser(username = "admin@vintly.co.kr", roles = "ADMIN")
    void detail_notFound_rendersHtml404() throws Exception {
        given(boardService.findById(999L)).willReturn(Optional.empty());

        mockMvc.perform(get("/admin/boards/999"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith("text/html"))
                .andExpect(content().string(containsString("해당 게시글을 찾을 수 없습니다.")));
    }

    @Test
    @DisplayName("관리자 게시글 삭제 POST 시 deleteBoardByAdmin을 호출하고 목록으로 리다이렉트한다.")
    @WithMockUser(username = "admin@vintly.co.kr", roles = "ADMIN")
    void deleteBoard_callsFacadeAndRedirects() throws Exception {
        mockMvc.perform(post("/admin/boards/7/delete").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/boards"))
                .andExpect(flash().attributeExists("successMessage"));

        verify(boardFacade).deleteBoardByAdmin(7L);
    }

    @Test
    @DisplayName("관리자 댓글 삭제 POST 시 BoardCommentService.deleteByAdmin을 호출하고 상세로 리다이렉트한다.")
    @WithMockUser(username = "admin@vintly.co.kr", roles = "ADMIN")
    void deleteComment_callsServiceAndRedirects() throws Exception {
        mockMvc.perform(post("/admin/boards/7/comments/100/delete").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/boards/7"))
                .andExpect(flash().attributeExists("successMessage"));

        verify(boardCommentService).deleteByAdmin(7L, 100L);
    }

    @Test
    @DisplayName("CSRF 토큰 없이 게시글 삭제 요청 시 403으로 차단된다.")
    @WithMockUser(username = "admin@vintly.co.kr", roles = "ADMIN")
    void deleteBoard_withoutCsrf_returns403() throws Exception {
        mockMvc.perform(post("/admin/boards/7/delete"))
                .andExpect(status().isForbidden());

        verify(boardFacade, never()).deleteBoardByAdmin(any());
    }
}
