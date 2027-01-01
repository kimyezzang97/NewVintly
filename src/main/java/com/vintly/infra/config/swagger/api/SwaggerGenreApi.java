package com.vintly.infra.config.swagger.api;

import com.vintly.interfaces.genre.GenreResponse;
import com.vintly.interfaces.presentation.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import java.util.List;

@Tag(name = "Genre", description = "빈티지 샵 장르 API")
public interface SwaggerGenreApi {

    @Operation(summary = "빈티지 샵 장르 목록 조회", description = "노출 순서대로 빈티지 샵 장르 전체 목록을 조회합니다.")
    ApiResponse<List<GenreResponse.Item>> getGenres();
}
