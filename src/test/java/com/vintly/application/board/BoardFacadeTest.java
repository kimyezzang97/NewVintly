package com.vintly.application.board;

import com.vintly.domain.block.service.MemberBlockService;
import com.vintly.domain.board.entity.Board;
import com.vintly.domain.board.entity.BoardImg;
import com.vintly.domain.board.service.BoardCommentService;
import com.vintly.domain.board.service.BoardImgService;
import com.vintly.domain.board.service.BoardLikeService;
import com.vintly.domain.board.service.BoardService;
import com.vintly.domain.img.service.ImgService;
import com.vintly.domain.member.Use;
import com.vintly.domain.member.entity.Member;
import com.vintly.domain.member.service.CustomUserDetails;
import com.vintly.domain.member.service.MemberService;
import com.vintly.interfaces.board.BoardException;
import com.vintly.interfaces.board.BoardLikeResponse;
import com.vintly.interfaces.board.BoardRequest;
import com.vintly.interfaces.board.BoardResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class BoardFacadeTest {

    @Mock private BoardService boardService;
    @Mock private BoardImgService boardImgService;
    @Mock private BoardCommentService boardCommentService;
    @Mock private BoardLikeService boardLikeService;
    @Mock private ImgService imgService;
    @Mock private MemberService memberService;
    @Mock private MemberBlockService memberBlockService;

    @InjectMocks
    private BoardFacade boardFacade;

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    @DisplayName("작성자가 아닌 사용자가 게시글 삭제를 시도하면 댓글·좋아요·이미지·파일을 건드리지 않고 403 예외를 던진다.")
    void deleteBoard_checksOwnershipBeforeDeletingAnything() {
        // Arrange
        Member writer = member(1L, "writer@test.local");
        Member intruder = member(2L, "intruder@test.local");
        Board board = board(10L, writer);

        authenticate(intruder);
        given(boardService.findById(10L)).willReturn(Optional.of(board));
        given(memberService.findByEmail(intruder.getEmail())).willReturn(Optional.of(intruder));

        // Act & Assert
        assertThatThrownBy(() -> boardFacade.deleteBoard(10L))
                .isInstanceOf(BoardException.BoardForbiddenException.class);

        verify(boardCommentService, never()).deleteAllByBoardId(any());
        verify(boardLikeService, never()).deleteAllLikesByBoard(any());
        verify(boardImgService, never()).deleteAll(anyList());
        verify(imgService, never()).deleteImgList(anyList());
        verify(boardService, never()).deleteByWriter(any(), any());
    }

    @Test
    @DisplayName("게시글 삭제 시 board_img·board_like·board_comment·board를 모두 삭제하고 물리 파일은 커밋 후 삭제한다.")
    void deleteBoard_deletesAllDbAssetsAndDefersPhysicalFileDeletionUntilCommit() {
        // Arrange
        Member writer = member(1L, "writer@test.local");
        Board board = board(10L, writer);
        BoardImg img1 = boardImg(101L, board, "https://vintly.co.kr/images/board/1.jpg", 1);
        BoardImg img2 = boardImg(102L, board, "https://vintly.co.kr/images/board/2.jpg", 2);

        authenticate(writer);
        TransactionSynchronizationManager.initSynchronization();
        given(boardService.findById(10L)).willReturn(Optional.of(board));
        given(memberService.findByEmail(writer.getEmail())).willReturn(Optional.of(writer));
        given(boardImgService.findImgEntityListByBoardId(10L)).willReturn(List.of(img1, img2));

        // Act
        boardFacade.deleteBoard(10L);

        // Assert — 커밋 전에는 DB만 삭제되고 물리 파일은 아직 삭제되지 않아야 한다
        verify(boardImgService).deleteAll(List.of(img1, img2));
        verify(boardLikeService).deleteAllLikesByBoard(board);
        verify(boardCommentService).deleteAllByBoardId(10L);
        verify(boardService).deleteByWriter(board, writer);
        verify(imgService, never()).deleteImgList(anyList());

        // 커밋 후 물리 파일 삭제
        triggerAfterCommit();
        verify(imgService).deleteImgList(List.of(
                "https://vintly.co.kr/images/board/1.jpg",
                "https://vintly.co.kr/images/board/2.jpg"
        ));
    }

    @Test
    @DisplayName("게시글 삭제 트랜잭션이 롤백되면 물리 파일은 삭제되지 않는다.")
    void deleteBoard_preservesPhysicalFilesOnRollback() {
        // Arrange
        Member writer = member(1L, "writer@test.local");
        Board board = board(10L, writer);
        BoardImg img1 = boardImg(101L, board, "https://vintly.co.kr/images/board/1.jpg", 1);

        authenticate(writer);
        TransactionSynchronizationManager.initSynchronization();
        given(boardService.findById(10L)).willReturn(Optional.of(board));
        given(memberService.findByEmail(writer.getEmail())).willReturn(Optional.of(writer));
        given(boardImgService.findImgEntityListByBoardId(10L)).willReturn(List.of(img1));

        // Act
        boardFacade.deleteBoard(10L);
        triggerAfterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK);

        // Assert
        verify(imgService, never()).deleteImgList(anyList());
    }

    @Test
    @DisplayName("관리자 게시글 삭제 시에도 board_img·board_like·board_comment·board를 정리하고 커밋 후 파일을 삭제한다.")
    void deleteBoardByAdmin_deletesAllAssetsAndDefersPhysicalFileDeletion() {
        // Arrange
        Member writer = member(1L, "writer@test.local");
        Board board = board(10L, writer);
        BoardImg img1 = boardImg(101L, board, "https://vintly.co.kr/images/board/1.jpg", 1);

        TransactionSynchronizationManager.initSynchronization();
        given(boardService.findById(10L)).willReturn(Optional.of(board));
        given(boardImgService.findImgEntityListByBoardId(10L)).willReturn(List.of(img1));

        // Act
        boardFacade.deleteBoardByAdmin(10L);

        // Assert
        verify(boardImgService).deleteAll(List.of(img1));
        verify(boardLikeService).deleteAllLikesByBoard(board);
        verify(boardCommentService).deleteAllByBoardId(10L);
        verify(boardService).deleteByAdmin(board);
        verify(imgService, never()).deleteImgList(anyList());

        triggerAfterCommit();
        verify(imgService).deleteImgList(List.of("https://vintly.co.kr/images/board/1.jpg"));
    }

    @Test
    @DisplayName("게시글 이미지 수정 시 1번 이미지를 삭제하면 남은 2번 이미지가 sortOrder=1 썸네일로 승격되고 새 이미지는 이어서 번호가 붙는다.")
    void updateBoard_reindexesRemainingImagesAndAppendsNewImages() {
        // Arrange
        Member writer = member(1L, "writer@test.local");
        Board board = board(10L, writer);
        BoardImg img1 = boardImg(101L, board, "https://vintly.co.kr/images/board/1.jpg", 1);
        BoardImg img2 = boardImg(102L, board, "https://vintly.co.kr/images/board/2.jpg", 2);
        MockMultipartFile newFile = new MockMultipartFile("imgList", "new.jpg", "image/jpeg", new byte[]{1, 2, 3});

        authenticate(writer);
        TransactionSynchronizationManager.initSynchronization();
        given(boardService.findById(10L)).willReturn(Optional.of(board));
        given(memberService.findByEmail(writer.getEmail())).willReturn(Optional.of(writer));
        given(boardImgService.findImgEntityListByBoardId(10L)).willReturn(List.of(img1, img2));
        given(imgService.uploadImgList(List.of(newFile), "board"))
                .willReturn(List.of("https://vintly.co.kr/images/board/new.jpg"));

        BoardRequest.UpdateBoard request = new BoardRequest.UpdateBoard(
                "수정 제목", "수정 본문", List.of(102L), List.of(newFile));

        // Act
        boardFacade.updateBoard(10L, request);

        // Assert
        assertThat(img2.getSortOrder()).isEqualTo(1);
        verify(boardImgService).deleteAll(List.of(img1));
        verify(boardImgService).saveImgList(List.of("https://vintly.co.kr/images/board/new.jpg"), board, 2);
        verify(imgService, never()).deleteImgList(anyList());

        triggerAfterCommit();
        verify(imgService).deleteImgList(List.of("https://vintly.co.kr/images/board/1.jpg"));
    }

    @Test
    @DisplayName("게시글 이미지 수정 시 유지 이미지 + 신규 이미지 합계가 10장을 초과하면 업로드·삭제 전에 차단한다.")
    void updateBoard_rejectsWhenTotalImagesExceedTen() {
        // Arrange
        Member writer = member(1L, "writer@test.local");
        Board board = board(10L, writer);
        List<BoardImg> existing = new ArrayList<>();
        List<Long> remainIds = new ArrayList<>();
        for (int i = 1; i <= 8; i++) {
            existing.add(boardImg(100L + i, board, "https://vintly.co.kr/images/board/" + i + ".jpg", i));
            remainIds.add(100L + i);
        }
        List<MultipartFile> newFiles = List.of(
                new MockMultipartFile("imgList", "n1.jpg", "image/jpeg", new byte[]{1}),
                new MockMultipartFile("imgList", "n2.jpg", "image/jpeg", new byte[]{1}),
                new MockMultipartFile("imgList", "n3.jpg", "image/jpeg", new byte[]{1})
        );

        authenticate(writer);
        given(boardService.findById(10L)).willReturn(Optional.of(board));
        given(memberService.findByEmail(writer.getEmail())).willReturn(Optional.of(writer));
        given(boardImgService.findImgEntityListByBoardId(10L)).willReturn(existing);

        BoardRequest.UpdateBoard request = new BoardRequest.UpdateBoard("제목", "본문", remainIds, newFiles);

        // Act & Assert
        assertThatThrownBy(() -> boardFacade.updateBoard(10L, request))
                .isInstanceOf(IllegalArgumentException.class);

        verify(boardImgService, never()).deleteAll(anyList());
        verify(imgService, never()).uploadImgList(anyList(), any());
        verify(imgService, never()).deleteImgList(anyList());
    }

    @Test
    @DisplayName("게시글 생성/수정 시 빈 MultipartFile은 무시하고 업로드를 건너뛴다.")
    void createAndUpdateBoard_ignoresEmptyMultipartFiles() {
        // Arrange
        Member writer = member(1L, "writer@test.local");
        Board board = board(10L, writer);
        MockMultipartFile emptyFile = new MockMultipartFile("images", "", "application/octet-stream", new byte[0]);

        authenticate(writer);
        given(memberService.findByEmail(writer.getEmail())).willReturn(Optional.of(writer));
        given(boardService.createBoard(writer, "제목", "본문")).willReturn(board);

        // Act
        boardFacade.createBoard(new BoardRequest.CreateBoard("제목", "본문", List.of(emptyFile)));

        // Assert
        verify(imgService, never()).uploadImgList(anyList(), any());
    }

    @Test
    @DisplayName("게시글 수정 중 DB 저장 실패로 롤백되면 새로 업로드된 파일은 보상 삭제되고 기존 파일은 보존된다.")
    void updateBoard_cleansUpUploadedFilesAndPreservesOldFilesOnRollback() {
        // Arrange
        Member writer = member(1L, "writer@test.local");
        Board board = board(10L, writer);
        BoardImg img1 = boardImg(101L, board, "https://vintly.co.kr/images/board/old.jpg", 1);
        MockMultipartFile newFile = new MockMultipartFile("imgList", "new.jpg", "image/jpeg", new byte[]{1, 2, 3});
        List<String> uploaded = List.of("https://vintly.co.kr/images/board/new.jpg");

        authenticate(writer);
        TransactionSynchronizationManager.initSynchronization();
        given(boardService.findById(10L)).willReturn(Optional.of(board));
        given(memberService.findByEmail(writer.getEmail())).willReturn(Optional.of(writer));
        given(boardImgService.findImgEntityListByBoardId(10L)).willReturn(List.of(img1));
        given(imgService.uploadImgList(List.of(newFile), "board")).willReturn(uploaded);
        willThrow(new RuntimeException("DB error")).given(boardImgService).saveImgList(uploaded, board, 1);

        BoardRequest.UpdateBoard request = new BoardRequest.UpdateBoard("제목", "본문", List.of(), List.of(newFile));

        // Act & Assert
        assertThatThrownBy(() -> boardFacade.updateBoard(10L, request))
                .isInstanceOf(RuntimeException.class);

        triggerAfterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<String>> captor = ArgumentCaptor.forClass(List.class);
        verify(imgService).deleteImgList(captor.capture());
        assertThat(captor.getValue()).containsExactly("https://vintly.co.kr/images/board/new.jpg");
    }

    @Test
    @DisplayName("게시글 상세 조회 시 incrementViewCount가 반영된 조회수(viewCount + 1)를 반환한다.")
    void getBoard_returnsIncrementedViewCount() {
        // Arrange
        Member writer = member(1L, "writer@test.local");
        Board board = board(10L, writer);
        ReflectionTestUtils.setField(board, "viewCount", 5);

        authenticate(writer);
        given(boardService.findById(10L)).willReturn(Optional.of(board));
        given(boardImgService.findImgListByBoardId(10L)).willReturn(List.of());
        given(memberBlockService.findBlockedIds(1L)).willReturn(List.of());
        given(boardCommentService.findCommentsByBoardId(10L, List.of())).willReturn(List.of());
        given(boardLikeService.getStatusForMember(10L, 1L)).willReturn(new BoardLikeResponse.BoardLike(false, 0L));

        // Act
        BoardResponse.BoardDetail detail = boardFacade.getBoard(10L);

        // Assert
        verify(boardService).incrementViewCount(10L);
        assertThat(detail.viewCount()).isEqualTo(6);
    }

    @Test
    @DisplayName("비로그인 사용자도 게시글 상세 조회 시 차단 필터 없이 liked=false로 정상 열람할 수 있다.")
    void getBoard_allowsAnonymousUser() {
        // Arrange — SecurityContext 비어 있음 (비로그인)
        Member writer = member(1L, "writer@test.local");
        Board board = board(10L, writer);
        ReflectionTestUtils.setField(board, "viewCount", 2);

        given(boardService.findById(10L)).willReturn(Optional.of(board));
        given(boardImgService.findImgListByBoardId(10L)).willReturn(List.of());
        given(boardCommentService.findCommentsByBoardId(10L, List.of())).willReturn(List.of());
        given(boardLikeService.getStatusForMember(10L, null)).willReturn(new BoardLikeResponse.BoardLike(false, 3L));

        // Act
        BoardResponse.BoardDetail detail = boardFacade.getBoard(10L);

        // Assert
        verify(memberBlockService, never()).findBlockedIds(any());
        assertThat(detail.liked()).isFalse();
        assertThat(detail.likeCount()).isEqualTo(3L);
        assertThat(detail.viewCount()).isEqualTo(3);
    }

    // --- helpers ---

    private Member member(Long id, String email) {
        return new Member(id, email, "pw", "nick" + id, "123456", "ROLE_USER", Use.Y, null, null);
    }

    private Board board(Long id, Member writer) {
        Board board = Board.create(writer, "제목", "본문");
        ReflectionTestUtils.setField(board, "boardId", id);
        return board;
    }

    private BoardImg boardImg(Long id, Board board, String path, int sortOrder) {
        BoardImg img = BoardImg.create(board, path, sortOrder);
        ReflectionTestUtils.setField(img, "boardImgId", id);
        return img;
    }

    private void authenticate(Member member) {
        CustomUserDetails principal = new CustomUserDetails(member);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }

    private void triggerAfterCommit() {
        for (TransactionSynchronization sync : TransactionSynchronizationManager.getSynchronizations()) {
            sync.afterCommit();
        }
        triggerAfterCompletion(TransactionSynchronization.STATUS_COMMITTED);
    }

    private void triggerAfterCompletion(int status) {
        for (TransactionSynchronization sync : TransactionSynchronizationManager.getSynchronizations()) {
            sync.afterCompletion(status);
        }
    }
}
