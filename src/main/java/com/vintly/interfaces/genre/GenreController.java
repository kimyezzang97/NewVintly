package com.vintly.interfaces.genre;

import com.vintly.domain.genre.service.GenreService;
import com.vintly.infra.config.swagger.api.SwaggerGenreApi;
import com.vintly.interfaces.presentation.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/genres")
@RequiredArgsConstructor
public class GenreController implements SwaggerGenreApi {

    private final GenreService genreService;

    @GetMapping
    public ApiResponse<List<GenreResponse.Item>> getGenres() {
        List<GenreResponse.Item> items = genreService.findAllGenres().stream()
                .map(GenreResponse.Item::from)
                .toList();
        return new ApiResponse<>(true, 200, "", items);
    }
}
