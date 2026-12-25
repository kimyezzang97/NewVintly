package com.vintly.interfaces.admin;

import com.vintly.application.admin.AdminReportFacade;
import com.vintly.domain.report.ReportStatus;
import com.vintly.domain.report.ReportTargetType;
import com.vintly.domain.report.dto.ReportInfo;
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
@RequestMapping("/admin/reports")
public class AdminReportController {

    private static final int PAGE_SIZE = 15;

    private final AdminReportFacade adminReportFacade;

    public AdminReportController(AdminReportFacade adminReportFacade) {
        this.adminReportFacade = adminReportFacade;
    }

    @GetMapping
    public String list(
            @RequestParam(required = false) ReportStatus status,
            @RequestParam(required = false) ReportTargetType targetType,
            @RequestParam(defaultValue = "0") int page,
            Model model
    ) {
        int safePage = Math.max(0, page);
        Page<ReportInfo.AdminSummary> reports = adminReportFacade.getReportPage(
                status, targetType, PageRequest.of(safePage, PAGE_SIZE));
        AdminReportFacade.ReportStatusCounts counts = adminReportFacade.getStatusCounts();

        model.addAttribute("activeMenu", "reports");
        model.addAttribute("pageTitle", "신고 관리");
        model.addAttribute("reports", reports);
        model.addAttribute("counts", counts);
        model.addAttribute("selectedStatus", status);
        model.addAttribute("selectedTargetType", targetType);
        model.addAttribute("targetTypes", ReportTargetType.values());
        return "admin/reports/list";
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable Long id, Model model) {
        AdminReportFacade.AdminReportDetail detail = adminReportFacade.getReportDetail(id);

        model.addAttribute("activeMenu", "reports");
        model.addAttribute("pageTitle", "신고 상세 #" + id);
        model.addAttribute("report", detail.report());
        model.addAttribute("target", detail.target());
        return "admin/reports/detail";
    }

    @PostMapping("/{id}/accept")
    public String accept(
            @PathVariable Long id,
            @RequestParam(defaultValue = "false") boolean deleteTarget,
            RedirectAttributes redirectAttributes
    ) {
        try {
            adminReportFacade.acceptReport(id, deleteTarget);
            redirectAttributes.addFlashAttribute("successMessage",
                    deleteTarget ? "신고를 승인하고 대상 콘텐츠를 삭제했습니다." : "신고를 승인(처리 완료)했습니다.");
        } catch (IllegalStateException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/admin/reports/" + id;
    }

    @PostMapping("/{id}/reject")
    public String reject(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        try {
            adminReportFacade.rejectReport(id);
            redirectAttributes.addFlashAttribute("successMessage", "신고를 기각 처리했습니다.");
        } catch (IllegalStateException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/admin/reports/" + id;
    }
}
