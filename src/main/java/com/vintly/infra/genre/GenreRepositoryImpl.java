package com.vintly.infra.genre;

import com.vintly.domain.genre.dto.GenreInfo;
import com.vintly.domain.genre.entity.Genre;
import com.vintly.domain.genre.entity.VintageGenre;
import com.vintly.domain.genre.entity.VintageRegisterRequestGenre;
import com.vintly.domain.genre.repo.GenreRepository;
import com.vintly.infra.feed.FeedGenreJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class GenreRepositoryImpl implements GenreRepository {

    private final GenreJpaRepository genreJpaRepository;
    private final VintageGenreJpaRepository vintageGenreJpaRepository;
    private final VintageRegisterRequestGenreJpaRepository requestGenreJpaRepository;
    private final FeedGenreJpaRepository feedGenreJpaRepository;
    private final GenreQueryDslRepository queryDslRepository;

    @Override
    public List<Genre> findAllOrdered() {
        return genreJpaRepository.findAllByOrderBySortOrderAscGenreIdAsc();
    }

    @Override
    public List<Genre> findAllByIdsOrdered(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return genreJpaRepository.findAllByGenreIdInOrderBySortOrderAscGenreIdAsc(ids);
    }

    @Override
    public Optional<Genre> findById(Long genreId) {
        return genreJpaRepository.findById(genreId);
    }

    @Override
    public boolean existsByName(String name) {
        return genreJpaRepository.existsByName(name);
    }

    @Override
    public boolean existsByNameAndIdNot(String name, Long excludeId) {
        return genreJpaRepository.existsByNameAndGenreIdNot(name, excludeId);
    }

    @Override
    public long count() {
        return genreJpaRepository.count();
    }

    @Override
    public Genre save(Genre genre) {
        return genreJpaRepository.save(genre);
    }

    @Override
    public void delete(Genre genre) {
        if (genre != null && genre.getGenreId() != null) {
            feedGenreJpaRepository.deleteAllByGenreId(genre.getGenreId());
        }
        genreJpaRepository.delete(genre);
    }

    @Override
    public List<GenreInfo.AdminSummary> findAdminGenreSummaries() {
        return queryDslRepository.findAdminGenreSummaries();
    }

    @Override
    public void saveVintageGenres(List<VintageGenre> mappings) {
        if (mappings != null && !mappings.isEmpty()) {
            vintageGenreJpaRepository.saveAll(mappings);
        }
    }

    @Override
    public void deleteVintageGenresByVintageId(Long vintageId) {
        vintageGenreJpaRepository.deleteAllByVintageId(vintageId);
    }

    @Override
    public void deleteVintageGenresByGenreId(Long genreId) {
        vintageGenreJpaRepository.deleteAllByGenreId(genreId);
    }

    @Override
    public Map<Long, List<GenreInfo.Item>> findGenresByVintageIds(Collection<Long> vintageIds) {
        return queryDslRepository.findGenresByVintageIds(vintageIds);
    }

    @Override
    public void saveRequestGenres(List<VintageRegisterRequestGenre> mappings) {
        if (mappings != null && !mappings.isEmpty()) {
            requestGenreJpaRepository.saveAll(mappings);
        }
    }

    @Override
    public void deleteRequestGenresByGenreId(Long genreId) {
        requestGenreJpaRepository.deleteAllByGenreId(genreId);
    }

    @Override
    public Map<Long, List<GenreInfo.Item>> findGenresByRequestIds(Collection<Long> requestIds) {
        return queryDslRepository.findGenresByRequestIds(requestIds);
    }
}
