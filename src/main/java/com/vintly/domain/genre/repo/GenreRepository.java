package com.vintly.domain.genre.repo;

import com.vintly.domain.genre.dto.GenreInfo;
import com.vintly.domain.genre.entity.Genre;
import com.vintly.domain.genre.entity.VintageGenre;
import com.vintly.domain.genre.entity.VintageRegisterRequestGenre;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface GenreRepository {

    List<Genre> findAllOrdered();

    List<Genre> findAllByIdsOrdered(Collection<Long> ids);

    Optional<Genre> findById(Long genreId);

    boolean existsByName(String name);

    boolean existsByNameAndIdNot(String name, Long excludeId);

    long count();

    Genre save(Genre genre);

    void delete(Genre genre);

    List<GenreInfo.AdminSummary> findAdminGenreSummaries();

    void saveVintageGenres(List<VintageGenre> mappings);

    void deleteVintageGenresByVintageId(Long vintageId);

    void deleteVintageGenresByGenreId(Long genreId);

    Map<Long, List<GenreInfo.Item>> findGenresByVintageIds(Collection<Long> vintageIds);

    void saveRequestGenres(List<VintageRegisterRequestGenre> mappings);

    void deleteRequestGenresByGenreId(Long genreId);

    Map<Long, List<GenreInfo.Item>> findGenresByRequestIds(Collection<Long> requestIds);
}
