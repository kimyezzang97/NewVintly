package com.vintly.interfaces.admin;

import com.vintly.domain.youtube.dto.YoutubeLinkInfo;
import com.vintly.domain.youtube.entity.YoutubeLink;
import com.vintly.domain.youtube.service.YoutubeLinkService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Controller
@RequestMapping("/admin/youtube-links")
public class AdminYoutubeController {

    private static final int PAGE_SIZE = 12;
    private static final Pattern YOUTUBE_ID_PATTERN = Pattern.compile(
            "(?:youtube\\.com/(?:watch\\?(?:.*&)?v=|shorts/|embed/|live/)|youtu\\.be/)([A-Za-z0-9_-]{11})"
    );

    private final YoutubeLinkService youtubeLinkService;

    public AdminYoutubeController(YoutubeLinkService youtubeLinkService) {
        this.youtubeLinkService = youtubeLinkService;
    }

    @GetMapping
    public String list(@RequestParam(defaultValue = "0") int page, Model model) {
        int safePage = Math.max(0, page);
        Page<YoutubeLinkInfo.YoutubeLinkSummary> links = youtubeLinkService.getYoutubeLinkList(
                PageRequest.of(safePage, PAGE_SIZE));

        Map<Long, String> thumbnails = new HashMap<>();
        for (YoutubeLinkInfo.YoutubeLinkSummary link : links.getContent()) {
            String thumb = extractThumbnailUrl(link.url());
            if (thumb != null) {
                thumbnails.put(link.youtubeLinkId(), thumb);
            }
        }

        model.addAttribute("activeMenu", "youtube");
        model.addAttribute("pageTitle", "유튜브 링크 관리");
        model.addAttribute("links", links);
        model.addAttribute("thumbnails", thumbnails);
        return "admin/youtube/list";
    }

    @GetMapping("/new")
    public String createForm(Model model) {
        populateFormModel(model, new AdminYoutubeForm(), false, null);
        return "admin/youtube/form";
    }

    @PostMapping
    public String create(
            @Valid @ModelAttribute("form") AdminYoutubeForm form,
            BindingResult bindingResult,
            Model model,
            RedirectAttributes redirectAttributes
    ) {
        if (bindingResult.hasErrors()) {
            populateFormModel(model, form, false, null);
            return "admin/youtube/form";
        }

        youtubeLinkService.create(
                form.trimmedUrl(),
                form.trimmedTitle(),
                form.normalizedDescription(),
                form.isAd()
        );
        redirectAttributes.addFlashAttribute("successMessage", "유튜브 링크가 등록되었습니다.");
        return "redirect:/admin/youtube-links";
    }

    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable Long id, Model model) {
        YoutubeLink link = youtubeLinkService.findById(id);
        populateFormModel(model, AdminYoutubeForm.from(link), true, id);
        return "admin/youtube/form";
    }

    @PostMapping("/{id}")
    public String update(
            @PathVariable Long id,
            @Valid @ModelAttribute("form") AdminYoutubeForm form,
            BindingResult bindingResult,
            Model model,
            RedirectAttributes redirectAttributes
    ) {
        if (bindingResult.hasErrors()) {
            populateFormModel(model, form, true, id);
            return "admin/youtube/form";
        }

        youtubeLinkService.update(
                id,
                form.trimmedUrl(),
                form.trimmedTitle(),
                form.normalizedDescription(),
                form.isAd()
        );
        redirectAttributes.addFlashAttribute("successMessage", "유튜브 링크가 수정되었습니다.");
        return "redirect:/admin/youtube-links";
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        youtubeLinkService.delete(id);
        redirectAttributes.addFlashAttribute("successMessage", "유튜브 링크가 삭제되었습니다.");
        return "redirect:/admin/youtube-links";
    }

    private void populateFormModel(Model model, AdminYoutubeForm form, boolean isEdit, Long linkId) {
        model.addAttribute("activeMenu", "youtube");
        model.addAttribute("pageTitle", isEdit ? "유튜브 링크 수정" : "새 유튜브 링크 등록");
        model.addAttribute("form", form);
        model.addAttribute("isEdit", isEdit);
        model.addAttribute("linkId", linkId);
    }

    static String extractThumbnailUrl(String url) {
        if (url == null || url.isBlank()) {
            return null;
        }
        Matcher matcher = YOUTUBE_ID_PATTERN.matcher(url);
        if (matcher.find()) {
            return "https://img.youtube.com/vi/" + matcher.group(1) + "/mqdefault.jpg";
        }
        return null;
    }
}
