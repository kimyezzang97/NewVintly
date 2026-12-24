package com.vintly.interfaces.admin;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
@RequestMapping("/admin")
public class AdminDashboardController {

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
        model.addAttribute("activeMenu", "dashboard");
        model.addAttribute("pageTitle", "대시보드");
        model.addAttribute("adminEmail", authentication != null ? authentication.getName() : "");
        return "admin/dashboard";
    }
}
