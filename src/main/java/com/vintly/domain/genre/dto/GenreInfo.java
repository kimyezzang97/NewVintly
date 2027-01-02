package com.vintly.domain.genre.dto;

import com.vintly.domain.genre.entity.Genre;

public class GenreInfo {

    public record Item(
            Long genreId,
            String name,
            int sortOrder
    ) {
        public static Item from(Genre genre) {
            return new Item(genre.getGenreId(), genre.getName(), genre.getSortOrder());
        }
    }

    public record AdminSummary(
            Long genreId,
            String name,
            int sortOrder,
            long vintageCount
    ) {}
}
