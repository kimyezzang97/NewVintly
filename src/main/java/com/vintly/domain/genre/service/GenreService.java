package com.vintly.domain.genre.service;

import com.vintly.domain.genre.dto.GenreInfo;
import com.vintly.domain.genre.entity.Genre;
import com.vintly.domain.genre.entity.VintageGenre;
import com.vintly.domain.genre.entity.VintageRegisterRequestGenre;
import com.vintly.domain.genre.repo.GenreRepository;
import com.vintly.domain.vintage.entity.Vintage;
import com.vintly.domain.vintagerequest.entity.VintageRegisterRequest;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class GenreService {

    public static final String VINTAGE_LIST_CACHE = "vintages_v2";
    public static final int MAX_GENRES_PER_SHOP = 3;

    private final GenreRepository genreRepository;

    @Transactional(readOnly = true)
    public List<GenreInfo.Item> findAllGenres() {
        return genreRepository.findAllOrdered().stream()
                .map(GenreInfo.Item::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<GenreInfo.AdminSummary> findAdminGenreSummaries() {
        return genreRepository.findAdminGenreSummaries();
    }

    @CacheEvict(cacheNames = VINTAGE_LIST_CACHE, allEntries = true)
    @Transactional(rollbackFor = Exception.class)
    public GenreInfo.Item createGenre(String name, int sortOrder) {
        String normalized = Genre.normalizeName(name);
        if (genreRepository.existsByName(normalized)) {
            throw new IllegalArgumentException("이미 등록된 장르명입니다: " + normalized);
        }
        try {
            Genre saved = genreRepository.save(Genre.create(normalized, sortOrder));
            return GenreInfo.Item.from(saved);
        } catch (DataIntegrityViolationException e) {
            throw new IllegalArgumentException("이미 등록된 장르명입니다: " + normalized);
        }
    }

    @CacheEvict(cacheNames = VINTAGE_LIST_CACHE, allEntries = true)
    @Transactional(rollbackFor = Exception.class)
    public GenreInfo.Item updateGenre(Long genreId, String name, int sortOrder) {
        Genre genre = genreRepository.findById(genreId)
                .orElseThrow(() -> new EntityNotFoundException("해당 장르를 찾을 수 없습니다."));
        String normalized = Genre.normalizeName(name);
        if (genreRepository.existsByNameAndIdNot(normalized, genreId)) {
            throw new IllegalArgumentException("이미 등록된 장르명입니다: " + normalized);
        }
        genre.update(normalized, sortOrder);
        return GenreInfo.Item.from(genre);
    }

    @CacheEvict(cacheNames = VINTAGE_LIST_CACHE, allEntries = true)
    @Transactional(rollbackFor = Exception.class)
    public void deleteGenre(Long genreId) {
        Genre genre = genreRepository.findById(genreId)
                .orElseThrow(() -> new EntityNotFoundException("해당 장르를 찾을 수 없습니다."));
        genreRepository.deleteVintageGenresByGenreId(genreId);
        genreRepository.deleteRequestGenresByGenreId(genreId);
        genreRepository.delete(genre);
    }

    @Transactional(rollbackFor = Exception.class)
    public void replaceVintageGenres(Vintage vintage, List<Long> genreIds) {
        genreRepository.deleteVintageGenresByVintageId(vintage.getVintageId());
        List<Genre> resolved = resolveDistinctGenres(genreIds);
        if (resolved.isEmpty()) {
            return;
        }
        List<VintageGenre> mappings = resolved.stream()
                .map(g -> VintageGenre.create(vintage, g))
                .toList();
        genreRepository.saveVintageGenres(mappings);
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteAllByVintageId(Long vintageId) {
        genreRepository.deleteVintageGenresByVintageId(vintageId);
    }

    @Transactional(readOnly = true)
    public Map<Long, List<GenreInfo.Item>> findGenresByVintageIds(Collection<Long> vintageIds) {
        return genreRepository.findGenresByVintageIds(vintageIds);
    }

    @Transactional(readOnly = true)
    public List<GenreInfo.Item> findGenresByVintageId(Long vintageId) {
        if (vintageId == null) return List.of();
        return genreRepository.findGenresByVintageIds(List.of(vintageId))
                .getOrDefault(vintageId, List.of());
    }

    @Transactional(rollbackFor = Exception.class)
    public void saveRequestGenres(VintageRegisterRequest request, List<Long> genreIds) {
        List<Genre> resolved = resolveDistinctGenres(genreIds);
        if (resolved.isEmpty()) {
            return;
        }
        List<VintageRegisterRequestGenre> mappings = resolved.stream()
                .map(g -> VintageRegisterRequestGenre.create(request, g))
                .toList();
        genreRepository.saveRequestGenres(mappings);
    }

    @Transactional(readOnly = true)
    public List<GenreInfo.Item> findGenresByRequestId(Long requestId) {
        if (requestId == null) return List.of();
        return genreRepository.findGenresByRequestIds(List.of(requestId))
                .getOrDefault(requestId, List.of());
    }

    @Transactional(readOnly = true)
    public Map<Long, List<GenreInfo.Item>> findGenresByRequestIds(Collection<Long> requestIds) {
        return genreRepository.findGenresByRequestIds(requestIds);
    }

    private List<Genre> resolveDistinctGenres(List<Long> genreIds) {
        if (genreIds == null || genreIds.isEmpty()) {
            return List.of();
        }
        Set<Long> uniqueIds = new LinkedHashSet<>();
        for (Long id : genreIds) {
            if (id != null && id > 0) {
                uniqueIds.add(id);
            }
        }
        if (uniqueIds.isEmpty()) {
            return List.of();
        }
        if (uniqueIds.size() > MAX_GENRES_PER_SHOP) {
            throw new IllegalArgumentException("장르는 최대 " + MAX_GENRES_PER_SHOP + "개까지 선택할 수 있습니다.");
        }
        return genreRepository.findAllByIdsOrdered(uniqueIds).stream()
                .filter(Objects::nonNull)
                .toList();
    }
}
