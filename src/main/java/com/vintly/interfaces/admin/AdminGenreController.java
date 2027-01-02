package com.vintly.interfaces.admin;

import com.vintly.domain.genre.dto.GenreInfo;
import com.vintly.domain.genre.service.GenreService;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@Controller
@RequestMapping("/admin/genres")
public class AdminGenreController {

    private final GenreService genreService;

    public AdminGenreController(GenreService genreService) {
        this.genreService = genreService;
    }

    @GetMapping
    public String list(Model model) {
        List<GenreInfo.AdminSummary> genres = genreService.findAdminGenreSummaries();
        int nextSortOrder = genres.stream()
                .mapToInt(GenreInfo.AdminSummary::sortOrder)
                .max()
                .orElse(0) + 1;

        model.addAttribute("activeMenu", "genres");
        model.addAttribute("pageTitle", "장르 관리");
        model.addAttribute("genres", genres);
        model.addAttribute("nextSortOrder", nextSortOrder);
        return "admin/genres/list";
    }

    @PostMapping
    public String create(
            @RequestParam String name,
            @RequestParam(defaultValue = "0") int sortOrder,
            RedirectAttributes redirectAttributes
    ) {
        try {
            genreService.createGenre(name, sortOrder);
            redirectAttributes.addFlashAttribute("successMessage", "장르가 추가되었습니다.");
        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/admin/genres";
    }

    @PostMapping("/{id}")
    public String update(
            @PathVariable Long id,
            @RequestParam String name,
            @RequestParam(defaultValue = "0") int sortOrder,
            RedirectAttributes redirectAttributes
    ) {
        try {
            genreService.updateGenre(id, name, sortOrder);
            redirectAttributes.addFlashAttribute("successMessage", "장르 정보가 수정되었습니다.");
        } catch (IllegalArgumentException | EntityNotFoundException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/admin/genres";
    }

    @PostMapping("/{id}/delete")
    public String delete(
            @PathVariable Long id,
            RedirectAttributes redirectAttributes
    ) {
        try {
            genreService.deleteGenre(id);
            redirectAttributes.addFlashAttribute("successMessage", "장르가 삭제되었습니다.");
        } catch (EntityNotFoundException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/admin/genres";
    }
}
