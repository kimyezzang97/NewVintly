package com.vintly.domain.genre;

import com.vintly.domain.genre.dto.GenreInfo;
import com.vintly.domain.genre.entity.Genre;
import com.vintly.domain.genre.entity.VintageGenre;
import com.vintly.domain.genre.repo.GenreRepository;
import com.vintly.domain.genre.service.GenreService;
import com.vintly.domain.vintage.entity.Vintage;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class GenreServiceTest {

    @Mock private GenreRepository genreRepository;

    @InjectMocks
    private GenreService genreService;

    @Test
    @DisplayName("장르 추가 시 이름을 trim해 저장하고 중복 이름은 거부한다.")
    void createGenre_savesAndRejectsDuplicate() {
        given(genreRepository.existsByName("아메카지")).willReturn(false);
        given(genreRepository.save(any(Genre.class))).willAnswer(inv -> {
            Genre g = inv.getArgument(0);
            ReflectionTestUtils.setField(g, "genreId", 1L);
            return g;
        });

        GenreInfo.Item created = genreService.createGenre("  아메카지  ", 1);
        assertThat(created.genreId()).isEqualTo(1L);
        assertThat(created.name()).isEqualTo("아메카지");
        assertThat(created.sortOrder()).isEqualTo(1);

        given(genreRepository.existsByName("워크웨어")).willReturn(true);
        assertThatThrownBy(() -> genreService.createGenre("워크웨어", 2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("이미 등록된 장르명");
    }

    @Test
    @DisplayName("장르 수정 시 다른 장르와 이름이 겹치면 예외를 던지고, 정상이면 이름과 순서를 수정한다.")
    void updateGenre_validatesDuplicateAndUpdates() {
        Genre existing = genre(1L, "아메카지", 1);
        given(genreRepository.findById(1L)).willReturn(Optional.of(existing));
        given(genreRepository.existsByNameAndIdNot("아메카지 클래식", 1L)).willReturn(false);

        GenreInfo.Item updated = genreService.updateGenre(1L, " 아메카지 클래식 ", 3);
        assertThat(updated.name()).isEqualTo("아메카지 클래식");
        assertThat(updated.sortOrder()).isEqualTo(3);

        given(genreRepository.existsByNameAndIdNot("워크웨어", 1L)).willReturn(true);
        assertThatThrownBy(() -> genreService.updateGenre(1L, "워크웨어", 3))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("장르 삭제 시 연결된 매장/요청 매핑을 먼저 정리한 뒤 장르를 삭제한다.")
    void deleteGenre_cleansUpMappingsAndDeletesGenre() {
        Genre existing = genre(5L, "스트리트", 5);
        given(genreRepository.findById(5L)).willReturn(Optional.of(existing));

        genreService.deleteGenre(5L);

        verify(genreRepository).deleteVintageGenresByGenreId(5L);
        verify(genreRepository).deleteRequestGenresByGenreId(5L);
        verify(genreRepository).delete(existing);

        given(genreRepository.findById(999L)).willReturn(Optional.empty());
        assertThatThrownBy(() -> genreService.deleteGenre(999L))
                .isInstanceOf(EntityNotFoundException.class);
    }

    @Test
    @DisplayName("매장 장르 교체 시 기존 매핑을 지우고 중복/유효하지 않은 ID를 제외해 새 매핑을 저장한다.")
    void replaceVintageGenres_replacesWithDistinctValidGenres() {
        Vintage vintage = Vintage.create("테스트 매장", "서울특별시", "마포구", "연남동 1-1",
                new BigDecimal("37.56"), new BigDecimal("126.92"), 10L);
        ReflectionTestUtils.setField(vintage, "vintageId", 10L);

        Genre g1 = genre(1L, "아메카지", 1);
        Genre g2 = genre(2L, "워크웨어", 2);
        given(genreRepository.findAllByIdsOrdered(any())).willReturn(List.of(g1, g2));

        genreService.replaceVintageGenres(vintage, List.of(1L, 1L, 2L, -1L));

        verify(genreRepository).deleteVintageGenresByVintageId(10L);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<VintageGenre>> captor = ArgumentCaptor.forClass(List.class);
        verify(genreRepository).saveVintageGenres(captor.capture());
        assertThat(captor.getValue()).hasSize(2);

        genreService.replaceVintageGenres(vintage, List.of());
        verify(genreRepository, never()).saveVintageGenres(List.of());
    }

    @Test
    @DisplayName("매장 장르는 중복 제외 최대 3개까지만 선택 가능하며 4개 이상이면 예외를 던진다.")
    void replaceVintageGenres_rejectsMoreThanThreeGenres() {
        Vintage vintage = Vintage.create("테스트 매장", "서울특별시", "마포구", "연남동 1-1",
                new BigDecimal("37.56"), new BigDecimal("126.92"), 10L);
        ReflectionTestUtils.setField(vintage, "vintageId", 10L);

        assertThatThrownBy(() -> genreService.replaceVintageGenres(vintage, List.of(1L, 2L, 3L, 4L)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("최대 3개");
    }

    private Genre genre(Long id, String name, int sortOrder) {
        Genre g = Genre.create(name, sortOrder);
        ReflectionTestUtils.setField(g, "genreId", id);
        return g;
    }
}
