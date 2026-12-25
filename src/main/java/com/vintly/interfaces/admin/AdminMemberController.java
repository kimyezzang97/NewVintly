package com.vintly.interfaces.admin;

import com.vintly.application.admin.AdminMemberFacade;
import com.vintly.domain.member.Use;
import com.vintly.domain.member.entity.Member;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin/members")
public class AdminMemberController {

    private static final int PAGE_SIZE = 15;

    private final AdminMemberFacade adminMemberFacade;

    public AdminMemberController(AdminMemberFacade adminMemberFacade) {
        this.adminMemberFacade = adminMemberFacade;
    }

    @GetMapping
    public String list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Use status,
            @RequestParam(defaultValue = "0") int page,
            Authentication authentication,
            Model model
    ) {
        int safePage = Math.max(0, page);
        Page<Member> members = adminMemberFacade.getMemberPage(
                keyword, status, PageRequest.of(safePage, PAGE_SIZE));
        AdminMemberFacade.MemberStatusCounts counts = adminMemberFacade.getStatusCounts();

        model.addAttribute("activeMenu", "members");
        model.addAttribute("pageTitle", "회원 관리");
        model.addAttribute("members", members);
        model.addAttribute("counts", counts);
        model.addAttribute("keyword", keyword != null ? keyword : "");
        model.addAttribute("selectedStatus", status);
        model.addAttribute("currentAdminEmail", authentication != null ? authentication.getName() : "");
        return "admin/members/list";
    }

    @PostMapping("/{id}/ban")
    public String ban(
            @PathVariable Long id,
            Authentication authentication,
            RedirectAttributes redirectAttributes
    ) {
        String adminEmail = authentication != null ? authentication.getName() : null;
        try {
            adminMemberFacade.banMember(id, adminEmail);
            redirectAttributes.addFlashAttribute("successMessage",
                    "회원이 추방 처리되었으며 기존 Access/Refresh 토큰이 즉시 무효화되었습니다.");
        } catch (IllegalStateException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/admin/members";
    }

    @PostMapping("/{id}/unban")
    public String unban(
            @PathVariable Long id,
            RedirectAttributes redirectAttributes
    ) {
        try {
            Use restored = adminMemberFacade.unbanMember(id);
            redirectAttributes.addFlashAttribute("successMessage",
                    "회원 추방이 해제되어 " + restored.getMessage() + "(" + restored.name() + ") 상태로 복구되었습니다.");
        } catch (IllegalStateException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/admin/members";
    }

    @PostMapping("/{id}/role")
    public String changeRole(
            @PathVariable Long id,
            @RequestParam String role,
            Authentication authentication,
            RedirectAttributes redirectAttributes
    ) {
        String adminEmail = authentication != null ? authentication.getName() : null;
        try {
            adminMemberFacade.changeRole(id, role, adminEmail);
            redirectAttributes.addFlashAttribute("successMessage", "회원 권한이 " + role + "(으)로 변경되었습니다.");
        } catch (IllegalStateException | IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/admin/members";
    }
}
