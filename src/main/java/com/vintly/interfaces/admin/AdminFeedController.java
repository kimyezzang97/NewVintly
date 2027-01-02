package com.vintly.interfaces.admin;

import com.vintly.application.feed.FeedFacade;
import com.vintly.domain.feed.dto.FeedInfo;
import com.vintly.domain.feed.repo.FeedRepository;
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

@Controller
@RequestMapping("/admin/feeds")
public class AdminFeedController {

    private static final int PAGE_SIZE = 15;

    private final FeedRepository feedRepository;
    private final FeedFacade feedFacade;

    public AdminFeedController(FeedRepository feedRepository, FeedFacade feedFacade) {
        this.feedRepository = feedRepository;
        this.feedFacade = feedFacade;
    }

    @GetMapping
    public String list(
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") int page,
            Model model
    ) {
        int safePage = Math.max(0, page);
        Page<FeedInfo.AdminSummary> feeds = feedRepository.findAdminFeeds(keyword, PageRequest.of(safePage, PAGE_SIZE));
        long totalCount = feedRepository.countAll();

        model.addAttribute("activeMenu", "feeds");
        model.addAttribute("pageTitle", "피드 관리");
        model.addAttribute("feeds", feeds);
        model.addAttribute("totalCount", totalCount);
        model.addAttribute("keyword", keyword != null ? keyword : "");
        return "admin/feeds/list";
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable Long id, Model model) {
        FeedInfo.Detail detail = feedFacade.getFeedDetail(id, null);

        model.addAttribute("activeMenu", "feeds");
        model.addAttribute("pageTitle", "피드 #" + id);
        model.addAttribute("feed", detail);
        return "admin/feeds/detail";
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        try {
            feedFacade.deleteFeedByAdmin(id);
            redirectAttributes.addFlashAttribute("successMessage", "피드가 삭제되었습니다.");
        } catch (EntityNotFoundException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/admin/feeds";
    }

    @PostMapping("/{id}/comments/{commentId}/delete")
    public String deleteComment(
            @PathVariable Long id,
            @PathVariable Long commentId,
            RedirectAttributes redirectAttributes
    ) {
        try {
            feedFacade.deleteCommentByAdmin(commentId);
            redirectAttributes.addFlashAttribute("successMessage", "피드 댓글이 삭제되었습니다.");
        } catch (EntityNotFoundException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/admin/feeds/" + id;
    }
}
