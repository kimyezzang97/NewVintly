package com.vintly.interfaces.admin;

import com.vintly.application.admin.AdminInquiryFacade;
import com.vintly.domain.inquiry.InquiryCategory;
import com.vintly.domain.inquiry.InquiryStatus;
import com.vintly.domain.inquiry.dto.InquiryInfo;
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
@RequestMapping("/admin/inquiries")
public class AdminInquiryController {

    private static final int PAGE_SIZE = 15;

    private final AdminInquiryFacade inquiryFacade;

    public AdminInquiryController(AdminInquiryFacade inquiryFacade) {
        this.inquiryFacade = inquiryFacade;
    }

    @GetMapping
    public String list(
            @RequestParam(required = false) InquiryStatus status,
            @RequestParam(required = false) InquiryCategory category,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") int page,
            Model model
    ) {
        int safePage = Math.max(0, page);
        Page<InquiryInfo.AdminSummary> inquiries = inquiryFacade.getInquiryPage(
                status, category, keyword, PageRequest.of(safePage, PAGE_SIZE));
        AdminInquiryFacade.StatusCounts counts = inquiryFacade.getStatusCounts();

        model.addAttribute("activeMenu", "inquiries");
        model.addAttribute("pageTitle", "문의 · 요청 관리");
        model.addAttribute("inquiries", inquiries);
        model.addAttribute("counts", counts);
        model.addAttribute("categories", InquiryCategory.values());
        model.addAttribute("selectedStatus", status);
        model.addAttribute("selectedCategory", category);
        model.addAttribute("keyword", keyword != null ? keyword : "");
        return "admin/inquiries/list";
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable Long id, Model model) {
        AdminInquiryFacade.AdminInquiryDetail detail = inquiryFacade.getInquiryDetail(id);

        model.addAttribute("activeMenu", "inquiries");
        model.addAttribute("pageTitle", "문의 · 요청 #" + id);
        model.addAttribute("inq", detail.inquiry());
        model.addAttribute("images", detail.images());
        return "admin/inquiries/detail";
    }

    @PostMapping("/{id}/in-progress")
    public String markInProgress(
            @PathVariable Long id,
            RedirectAttributes redirectAttributes
    ) {
        try {
            inquiryFacade.markInProgress(id);
            redirectAttributes.addFlashAttribute("successMessage", "문의를 확인 중 상태로 변경했습니다.");
        } catch (IllegalStateException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/admin/inquiries/" + id;
    }

    @PostMapping("/{id}/reply")
    public String saveReply(
            @PathVariable Long id,
            @RequestParam String adminReply,
            RedirectAttributes redirectAttributes
    ) {
        try {
            inquiryFacade.saveReply(id, adminReply);
            redirectAttributes.addFlashAttribute("successMessage", "답변이 저장되었습니다.");
        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/admin/inquiries/" + id;
    }
}
