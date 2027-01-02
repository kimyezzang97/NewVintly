package com.vintly.interfaces.admin;

import com.vintly.application.admin.AdminVintageRegisterRequestFacade;
import com.vintly.domain.genre.dto.GenreInfo;
import com.vintly.domain.vintage.entity.Vintage;
import com.vintly.domain.vintagerequest.VintageRegisterRequestStatus;
import com.vintly.domain.vintagerequest.dto.VintageRegisterRequestInfo;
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

import java.net.URI;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

@Controller
@RequestMapping("/admin/vintage-requests")
public class AdminVintageRegisterRequestController {

    private static final int PAGE_SIZE = 15;
    private static final Set<String> INSTAGRAM_HOSTS = Set.of(
            "instagram.com", "www.instagram.com", "m.instagram.com", "instagr.am", "www.instagr.am"
    );
    private static final Pattern INSTAGRAM_HANDLE_PATTERN =
            Pattern.compile("^(?!\\.)(?!.*\\.\\.)[A-Za-z0-9._]{1,64}(?<!\\.)$");

    private final AdminVintageRegisterRequestFacade requestFacade;

    public AdminVintageRegisterRequestController(AdminVintageRegisterRequestFacade requestFacade) {
        this.requestFacade = requestFacade;
    }

    @GetMapping
    public String list(
            @RequestParam(required = false) VintageRegisterRequestStatus status,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") int page,
            Model model
    ) {
        int safePage = Math.max(0, page);
        Page<VintageRegisterRequestInfo.AdminSummary> requests = requestFacade.getRequestPage(
                status, keyword, PageRequest.of(safePage, PAGE_SIZE));
        AdminVintageRegisterRequestFacade.StatusCounts counts = requestFacade.getStatusCounts();

        model.addAttribute("activeMenu", "vintageRequests");
        model.addAttribute("pageTitle", "매장 등록 요청");
        model.addAttribute("requests", requests);
        model.addAttribute("counts", counts);
        model.addAttribute("selectedStatus", status);
        model.addAttribute("keyword", keyword != null ? keyword : "");
        return "admin/vintage-requests/list";
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable Long id, Model model) {
        AdminVintageRegisterRequestFacade.AdminRequestDetail detail = requestFacade.getRequestDetail(id);
        VintageRegisterRequestInfo.AdminSummary request = detail.request();

        model.addAttribute("activeMenu", "vintageRequests");
        model.addAttribute("pageTitle", "매장 등록 요청 #" + id);
        model.addAttribute("req", request);
        model.addAttribute("images", detail.images());
        model.addAttribute("genres", detail.genres());
        model.addAttribute("requestedGenreIds", detail.genres().stream().map(GenreInfo.Item::genreId).toList());
        model.addAttribute("instagramUrl", resolveInstagramUrl(request.instagram()));
        return "admin/vintage-requests/detail";
    }

    @PostMapping("/{id}/approve")
    public String approve(
            @PathVariable Long id,
            @RequestParam(required = false) String adminMemo,
            RedirectAttributes redirectAttributes
    ) {
        try {
            requestFacade.approveRequest(id, adminMemo);
            redirectAttributes.addFlashAttribute("successMessage", "매장 등록 요청을 승인 처리했습니다.");
        } catch (IllegalStateException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/admin/vintage-requests/" + id;
    }

    @PostMapping("/{id}/reject")
    public String reject(
            @PathVariable Long id,
            @RequestParam(required = false) String adminMemo,
            RedirectAttributes redirectAttributes
    ) {
        try {
            requestFacade.rejectRequest(id, adminMemo);
            redirectAttributes.addFlashAttribute("successMessage", "매장 등록 요청을 반려 처리했습니다.");
        } catch (IllegalStateException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/admin/vintage-requests/" + id;
    }

    private String resolveInstagramUrl(String raw) {
        String normalized = Vintage.normalizeInstagram(raw);
        if (normalized == null) {
            return null;
        }
        String lower = normalized.toLowerCase(Locale.ROOT);
        if (lower.startsWith("http://") || lower.startsWith("https://")
                || lower.startsWith("instagram.com/") || lower.startsWith("www.instagram.com/")
                || lower.startsWith("m.instagram.com/") || lower.startsWith("instagr.am/")) {
            String candidate = (lower.startsWith("http://") || lower.startsWith("https://"))
                    ? normalized
                    : "https://" + normalized;
            try {
                URI uri = URI.create(candidate);
                String host = uri.getHost() != null ? uri.getHost().toLowerCase(Locale.ROOT) : "";
                String path = uri.getPath() != null ? uri.getPath().trim() : "";
                if (INSTAGRAM_HOSTS.contains(host) && !path.isEmpty() && !path.equals("/")) {
                    return "https://www.instagram.com" + path;
                }
            } catch (IllegalArgumentException ignored) {
                return null;
            }
            return null;
        }

        String handle = normalized.replaceFirst("^@+", "");
        if (INSTAGRAM_HANDLE_PATTERN.matcher(handle).matches()) {
            return "https://www.instagram.com/" + handle + "/";
        }
        return null;
    }
}
