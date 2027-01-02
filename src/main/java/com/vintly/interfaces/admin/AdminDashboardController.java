package com.vintly.interfaces.admin;

import com.vintly.application.admin.AdminDashboardFacade;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
@RequestMapping("/admin")
public class AdminDashboardController {

    private final AdminDashboardFacade adminDashboardFacade;

    public AdminDashboardController(AdminDashboardFacade adminDashboardFacade) {
        this.adminDashboardFacade = adminDashboardFacade;
    }

    @GetMapping("/login")
    public String loginPage(
            @RequestParam(required = false) Boolean error,
            @RequestParam(required = false) Boolean logout,
            @RequestParam(required = false) Boolean denied,
            Model model
    ) {
        model.addAttribute("loginError", Boolean.TRUE.equals(error));
        model.addAttribute("loggedOut", Boolean.TRUE.equals(logout));
        model.addAttribute("accessDenied", Boolean.TRUE.equals(denied));
        return "admin/login";
    }

    @GetMapping({"", "/"})
    public String dashboard(Authentication authentication, Model model) {
        AdminDashboardFacade.DashboardStats stats = adminDashboardFacade.getDashboardStats();

        model.addAttribute("activeMenu", "dashboard");
        model.addAttribute("pageTitle", "대시보드");
        model.addAttribute("adminEmail", authentication != null ? authentication.getName() : "");
        model.addAttribute("vintageCount", stats.vintageCount());
        model.addAttribute("pendingReportCount", stats.pendingReportCount());
        model.addAttribute("memberCount", stats.memberCount());
        model.addAttribute("boardCount", stats.boardCount());
        model.addAttribute("youtubeCount", stats.youtubeCount());
        model.addAttribute("pendingShopRequestCount", stats.pendingShopRequestCount());
        model.addAttribute("unansweredInquiryCount", stats.unansweredInquiryCount());
        model.addAttribute("recentPendingReports", stats.recentPendingReports());
        return "admin/dashboard";
    }
}
