package com.vintly.interfaces.admin;

import com.vintly.application.vintage.VintageFacade;
import com.vintly.domain.genre.dto.GenreInfo;
import com.vintly.domain.genre.service.GenreService;
import com.vintly.domain.vintage.dto.VintageInfo;
import com.vintly.domain.vintage.entity.Vintage;
import com.vintly.domain.vintage.service.VintageService;
import com.vintly.domain.vintagecomment.service.VintageCommentService;
import com.vintly.domain.vintageimg.service.VintageImgService;
import com.vintly.domain.vintagelike.service.VintageLikeService;
import com.vintly.interfaces.vintagecomment.VintageCommentException;
import jakarta.persistence.EntityNotFoundException;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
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

import java.net.URI;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

@Controller
@RequestMapping("/admin/vintages")
public class AdminVintageController {

    private static final int MAX_IMAGE_COUNT = 10;
    private static final int PAGE_SIZE = 15;
    private static final Set<String> INSTAGRAM_HOSTS = Set.of(
            "instagram.com", "www.instagram.com", "m.instagram.com", "instagr.am", "www.instagr.am"
    );
    private static final Pattern INSTAGRAM_HANDLE_PATTERN =
            Pattern.compile("^(?!\\.)(?!.*\\.\\.)[A-Za-z0-9._]{1,64}(?<!\\.)$");

    private final VintageService vintageService;
    private final VintageImgService vintageImgService;
    private final VintageLikeService vintageLikeService;
    private final VintageCommentService vintageCommentService;
    private final VintageFacade vintageFacade;
    private final GenreService genreService;
    private final String kakaoMapJsKey;

    public AdminVintageController(
            VintageService vintageService,
            VintageImgService vintageImgService,
            VintageLikeService vintageLikeService,
            VintageCommentService vintageCommentService,
            VintageFacade vintageFacade,
            GenreService genreService,
            @Value("${kakao.map.js-key:}") String kakaoMapJsKey
    ) {
        this.vintageService = vintageService;
        this.vintageImgService = vintageImgService;
        this.vintageLikeService = vintageLikeService;
        this.vintageCommentService = vintageCommentService;
        this.vintageFacade = vintageFacade;
        this.genreService = genreService;
        this.kakaoMapJsKey = kakaoMapJsKey != null ? kakaoMapJsKey.trim() : "";
    }

    @GetMapping
    public String list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String state,
            @RequestParam(required = false) String district,
            @RequestParam(defaultValue = "0") int page,
            Model model
    ) {
        int safePage = Math.max(0, page);
        Page<VintageInfo.AdminSummary> vintages = vintageService.findAdminVintages(
                keyword, state, district, PageRequest.of(safePage, PAGE_SIZE));
        List<String> states = vintageService.findDistinctStates();
        long totalCount = vintageService.countAll();

        model.addAttribute("activeMenu", "vintages");
        model.addAttribute("pageTitle", "빈티지 매장 관리");
        model.addAttribute("vintages", vintages);
        model.addAttribute("totalCount", totalCount);
        model.addAttribute("states", states);
        model.addAttribute("keyword", keyword != null ? keyword : "");
        model.addAttribute("selectedState", state != null ? state : "");
        model.addAttribute("district", district != null ? district : "");
        return "admin/vintages/list";
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable Long id, Model model) {
        Vintage vintage = vintageService.findBasicInfoById(id)
                .orElseThrow(() -> new EntityNotFoundException("해당 빈티지 매장을 찾을 수 없습니다."));
        List<VintageInfo.Image> images = vintageImgService.findImgListByVintageId(id);
        int likeCount = vintageLikeService.countLikesByVintageId(id);
        List<VintageInfo.Comment> comments = vintageCommentService.findCommentsByVintageId(id, List.of());
        List<CommentThread> commentThreads = buildCommentThreads(comments);

        VintageInfo.Image primaryImage = images.stream()
                .filter(img -> vintage.getVintageImageId() != null
                        && vintage.getVintageImageId().equals(img.vintageImgId()))
                .findFirst()
                .orElse(images.isEmpty() ? null : images.get(0));

        long rootCommentCount = comments.stream()
                .filter(c -> c.parentCommentId() == null || c.parentCommentId() == 0L)
                .count();
        long replyCommentCount = comments.size() - rootCommentCount;

        model.addAttribute("activeMenu", "vintages");
        model.addAttribute("pageTitle", vintage.getName());
        model.addAttribute("vintage", vintage);
        model.addAttribute("genres", genreService.findGenresByVintageId(id));
        model.addAttribute("instagramUrl", resolveInstagramUrl(vintage.getInstagram()));
        model.addAttribute("images", images);
        model.addAttribute("primaryImage", primaryImage);
        model.addAttribute("likeCount", likeCount);
        model.addAttribute("commentThreads", commentThreads);
        model.addAttribute("totalCommentCount", comments.size());
        model.addAttribute("rootCommentCount", rootCommentCount);
        model.addAttribute("replyCommentCount", replyCommentCount);
        model.addAttribute("kakaoMapJsKey", kakaoMapJsKey);
        return "admin/vintages/detail";
    }

    @PostMapping("/{id}/comments/{commentId}/delete")
    public String deleteComment(
            @PathVariable Long id,
            @PathVariable Long commentId,
            RedirectAttributes redirectAttributes
    ) {
        try {
            vintageCommentService.deleteByAdmin(id, commentId);
            redirectAttributes.addFlashAttribute("successMessage", "댓글이 삭제되었습니다.");
        } catch (VintageCommentException.CommentNotFoundException e) {
            redirectAttributes.addFlashAttribute("errorMessage", "이미 삭제되었거나 존재하지 않는 댓글입니다.");
        }
        return "redirect:/admin/vintages/" + id;
    }

    @GetMapping("/new")
    public String createForm(
            @RequestParam(required = false) String name,
            @RequestParam(required = false) String instagram,
            @RequestParam(required = false) String requestedAddress,
            @RequestParam(required = false) List<Long> genreIds,
            Model model
    ) {
        AdminVintageForm form = new AdminVintageForm();
        if (name != null && !name.isBlank()) {
            form.setName(name.trim());
        }
        if (instagram != null && !instagram.isBlank()) {
            form.setInstagram(instagram.trim());
        }
        if (genreIds != null && !genreIds.isEmpty()) {
            form.setGenreIds(new ArrayList<>(genreIds));
        }
        if (requestedAddress != null && !requestedAddress.isBlank()) {
            model.addAttribute("requestedAddress", requestedAddress.trim());
        }
        populateFormModel(model, form, false, null, List.of(), null);
        return "admin/vintages/form";
    }

    @PostMapping
    public String create(
            @Valid @ModelAttribute("form") AdminVintageForm form,
            BindingResult bindingResult,
            Model model,
            RedirectAttributes redirectAttributes
    ) {
        int imageCount = form.nonEmptyImages().size();
        if (imageCount == 0) {
            bindingResult.rejectValue("images", "NotEmpty", "이미지는 1장 이상 업로드해야 합니다.");
        } else if (imageCount > MAX_IMAGE_COUNT) {
            bindingResult.rejectValue("images", "Size", "이미지는 최대 " + MAX_IMAGE_COUNT + "장까지 업로드 가능합니다.");
        }

        if (bindingResult.hasErrors()) {
            populateFormModel(model, form, false, null, List.of(), null);
            return "admin/vintages/form";
        }

        try {
            vintageFacade.createVintage(form.toCreateRequest());
        } catch (IllegalArgumentException e) {
            model.addAttribute("formError", e.getMessage());
            populateFormModel(model, form, false, null, List.of(), null);
            return "admin/vintages/form";
        }

        redirectAttributes.addFlashAttribute("successMessage", "빈티지 매장이 등록되었습니다.");
        return "redirect:/admin/vintages";
    }

    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable Long id, Model model) {
        Vintage vintage = vintageService.findBasicInfoById(id)
                .orElseThrow(() -> new EntityNotFoundException("해당 빈티지 매장을 찾을 수 없습니다."));
        List<VintageInfo.Image> existingImages = vintageImgService.findImgListByVintageId(id);
        List<Long> existingIds = existingImages.stream()
                .map(VintageInfo.Image::vintageImgId)
                .toList();

        List<Long> existingGenreIds = genreService.findGenresByVintageId(id).stream()
                .map(GenreInfo.Item::genreId)
                .toList();

        AdminVintageForm form = AdminVintageForm.from(vintage, existingIds, existingGenreIds);
        populateFormModel(model, form, true, id, existingImages, vintage.getVintageImageId());
        return "admin/vintages/form";
    }

    @PostMapping("/{id}")
    public String update(
            @PathVariable Long id,
            @Valid @ModelAttribute("form") AdminVintageForm form,
            BindingResult bindingResult,
            Model model,
            RedirectAttributes redirectAttributes
    ) {
        int keptCount = form.getRemainImgIdList() != null ? form.getRemainImgIdList().size() : 0;
        int newCount = form.nonEmptyImages().size();
        int totalImageCount = keptCount + newCount;
        if (totalImageCount == 0) {
            bindingResult.rejectValue("images", "NotEmpty", "매장 이미지는 최소 1장 이상 유지하거나 등록해야 합니다.");
        } else if (totalImageCount > MAX_IMAGE_COUNT) {
            bindingResult.rejectValue("images", "Size", "이미지는 최대 " + MAX_IMAGE_COUNT + "장까지 업로드 가능합니다.");
        }

        if (bindingResult.hasErrors()) {
            populateExistingEditModel(id, form, model);
            return "admin/vintages/form";
        }

        try {
            vintageFacade.updateVintage(id, form.toUpdateRequest());
        } catch (IllegalArgumentException e) {
            model.addAttribute("formError", e.getMessage());
            populateExistingEditModel(id, form, model);
            return "admin/vintages/form";
        }

        redirectAttributes.addFlashAttribute("successMessage", "빈티지 매장 정보가 수정되었습니다.");
        return "redirect:/admin/vintages/" + id;
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        vintageFacade.deleteVintage(id);
        redirectAttributes.addFlashAttribute("successMessage", "빈티지 매장이 삭제되었습니다.");
        return "redirect:/admin/vintages";
    }

    private void populateExistingEditModel(Long id, AdminVintageForm form, Model model) {
        Vintage vintage = vintageService.findBasicInfoById(id)
                .orElseThrow(() -> new EntityNotFoundException("해당 빈티지 매장을 찾을 수 없습니다."));
        List<VintageInfo.Image> existingImages = vintageImgService.findImgListByVintageId(id);
        populateFormModel(model, form, true, id, existingImages, vintage.getVintageImageId());
    }

    private void populateFormModel(
            Model model,
            AdminVintageForm form,
            boolean isEdit,
            Long vintageId,
            List<VintageInfo.Image> existingImages,
            Long thumbnailId
    ) {
        model.addAttribute("activeMenu", "vintages");
        model.addAttribute("pageTitle", isEdit ? "빈티지 매장 수정" : "새 빈티지 매장 등록");
        model.addAttribute("form", form);
        model.addAttribute("isEdit", isEdit);
        model.addAttribute("vintageId", vintageId);
        model.addAttribute("existingImages", existingImages);
        model.addAttribute("thumbnailId", thumbnailId);
        model.addAttribute("allGenres", genreService.findAllGenres());
        model.addAttribute("kakaoMapJsKey", kakaoMapJsKey);
    }

    private List<CommentThread> buildCommentThreads(List<VintageInfo.Comment> comments) {
        if (comments == null || comments.isEmpty()) {
            return List.of();
        }
        Map<Long, List<VintageInfo.Comment>> repliesByParent = new LinkedHashMap<>();
        List<VintageInfo.Comment> roots = new ArrayList<>();

        for (VintageInfo.Comment comment : comments) {
            if (comment.parentCommentId() == null || comment.parentCommentId() == 0L) {
                roots.add(comment);
            } else {
                repliesByParent.computeIfAbsent(comment.parentCommentId(), k -> new ArrayList<>())
                        .add(comment);
            }
        }

        List<CommentThread> threads = new ArrayList<>();
        for (VintageInfo.Comment root : roots) {
            List<VintageInfo.Comment> replies = repliesByParent.remove(root.commentId());
            if (replies != null) {
                replies.sort(Comparator.comparing(VintageInfo.Comment::createdAt,
                        Comparator.nullsLast(Comparator.naturalOrder())));
            }
            threads.add(new CommentThread(root, replies != null ? replies : List.of()));
        }

        // 혹시 부모 댓글이 누락된 대댓글이 남아 있으면 단독 항목으로 노출해 누락을 방지한다
        for (List<VintageInfo.Comment> orphanReplies : repliesByParent.values()) {
            for (VintageInfo.Comment orphan : orphanReplies) {
                threads.add(new CommentThread(orphan, List.of()));
            }
        }
        return threads;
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

    public record CommentThread(
            VintageInfo.Comment root,
            List<VintageInfo.Comment> replies
    ) {}
}
