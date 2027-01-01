package com.vintly.interfaces.genre;

import com.vintly.domain.genre.dto.GenreInfo;
import io.swagger.v3.oas.annotations.media.Schema;

public class GenreResponse {

    public record Item(
            @Schema(description = "장르 ID")
            Long genreId,

            @Schema(description = "장르명")
            String name,

            @Schema(description = "노출 순서")
            int sortOrder
    ) {
        public static Item from(GenreInfo.Item info) {
            return new Item(info.genreId(), info.name(), info.sortOrder());
        }
    }
}
