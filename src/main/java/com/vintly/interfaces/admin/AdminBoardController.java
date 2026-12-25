package com.vintly.interfaces.admin;

import com.vintly.application.board.BoardFacade;
import com.vintly.domain.board.dto.BoardInfo;
import com.vintly.domain.board.entity.Board;
import com.vintly.domain.board.service.BoardCommentService;
import com.vintly.domain.board.service.BoardImgService;
import com.vintly.domain.board.service.BoardLikeService;
import com.vintly.domain.board.service.BoardService;
import com.vintly.interfaces.board.BoardCommentException;
import com.vintly.interfaces.board.BoardException;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/admin/boards")
public class AdminBoardController {

    private static final int PAGE_SIZE = 15;

    private final BoardService boardService;
    private final BoardImgService boardImgService;
    private final BoardLikeService boardLikeService;
    private final BoardCommentService boardCommentService;
    private final BoardFacade boardFacade;

    public AdminBoardController(
            BoardService boardService,
            BoardImgService boardImgService,
            BoardLikeService boardLikeService,
            BoardCommentService boardCommentService,
            BoardFacade boardFacade
    ) {
        this.boardService = boardService;
        this.boardImgService = boardImgService;
        this.boardLikeService = boardLikeService;
        this.boardCommentService = boardCommentService;
        this.boardFacade = boardFacade;
    }

    @GetMapping
    public String list(
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") int page,
            Model model
    ) {
        int safePage = Math.max(0, page);
        Page<BoardInfo.BoardSummary> boards = boardService.getBoardList(
                keyword, PageRequest.of(safePage, PAGE_SIZE), List.of());

        model.addAttribute("activeMenu", "boards");
        model.addAttribute("pageTitle", "게시판 관리");
        model.addAttribute("boards", boards);
        model.addAttribute("keyword", keyword != null ? keyword : "");
        return "admin/boards/list";
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable Long id, Model model) {
        Board board = boardService.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("해당 게시글을 찾을 수 없습니다."));
        List<BoardInfo.BoardImgInfo> images = boardImgService.findImgListByBoardId(id);
        int likeCount = boardLikeService.countLikesByBoardId(id);
        List<BoardInfo.Comment> comments = boardCommentService.findCommentsByBoardId(id, List.of());
        List<BoardCommentThread> commentThreads = buildCommentThreads(comments);

        long rootCommentCount = comments.stream()
                .filter(c -> c.parentId() == null || c.parentId() == 0L)
                .count();
        long replyCommentCount = comments.size() - rootCommentCount;

        model.addAttribute("activeMenu", "boards");
        model.addAttribute("pageTitle", "게시글 #" + id);
        model.addAttribute("board", board);
        model.addAttribute("images", images);
        model.addAttribute("likeCount", likeCount);
        model.addAttribute("commentThreads", commentThreads);
        model.addAttribute("totalCommentCount", comments.size());
        model.addAttribute("rootCommentCount", rootCommentCount);
        model.addAttribute("replyCommentCount", replyCommentCount);
        return "admin/boards/detail";
    }

    @PostMapping("/{id}/delete")
    public String deleteBoard(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        try {
            boardFacade.deleteBoardByAdmin(id);
            redirectAttributes.addFlashAttribute("successMessage", "게시글이 삭제되었습니다.");
        } catch (BoardException.BoardNotFoundException e) {
            redirectAttributes.addFlashAttribute("errorMessage", "이미 삭제되었거나 존재하지 않는 게시글입니다.");
        }
        return "redirect:/admin/boards";
    }

    @PostMapping("/{boardId}/comments/{commentId}/delete")
    public String deleteComment(
            @PathVariable Long boardId,
            @PathVariable Long commentId,
            RedirectAttributes redirectAttributes
    ) {
        try {
            boardCommentService.deleteByAdmin(boardId, commentId);
            redirectAttributes.addFlashAttribute("successMessage", "댓글이 삭제되었습니다.");
        } catch (BoardCommentException.CommentNotFoundException e) {
            redirectAttributes.addFlashAttribute("errorMessage", "이미 삭제되었거나 존재하지 않는 댓글입니다.");
        }
        return "redirect:/admin/boards/" + boardId;
    }

    private List<BoardCommentThread> buildCommentThreads(List<BoardInfo.Comment> comments) {
        if (comments == null || comments.isEmpty()) {
            return List.of();
        }
        Map<Long, List<BoardInfo.Comment>> repliesByParent = new LinkedHashMap<>();
        List<BoardInfo.Comment> roots = new ArrayList<>();

        for (BoardInfo.Comment comment : comments) {
            if (comment.parentId() == null || comment.parentId() == 0L) {
                roots.add(comment);
            } else {
                repliesByParent.computeIfAbsent(comment.parentId(), k -> new ArrayList<>())
                        .add(comment);
            }
        }

        List<BoardCommentThread> threads = new ArrayList<>();
        for (BoardInfo.Comment root : roots) {
            List<BoardInfo.Comment> replies = repliesByParent.remove(root.commentId());
            if (replies != null) {
                replies.sort(Comparator.comparing(BoardInfo.Comment::createdAt,
                        Comparator.nullsLast(Comparator.naturalOrder())));
            }
            threads.add(new BoardCommentThread(root, replies != null ? replies : List.of()));
        }

        for (List<BoardInfo.Comment> orphanReplies : repliesByParent.values()) {
            for (BoardInfo.Comment orphan : orphanReplies) {
                threads.add(new BoardCommentThread(orphan, List.of()));
            }
        }
        return threads;
    }

    public record BoardCommentThread(
            BoardInfo.Comment root,
            List<BoardInfo.Comment> replies
    ) {}
}
