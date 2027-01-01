package com.vintly.infra.genre;

import com.vintly.domain.genre.entity.Genre;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface GenreJpaRepository extends JpaRepository<Genre, Long> {

    List<Genre> findAllByOrderBySortOrderAscGenreIdAsc();

    List<Genre> findAllByGenreIdInOrderBySortOrderAscGenreIdAsc(Collection<Long> genreIds);

    boolean existsByName(String name);

    boolean existsByNameAndGenreIdNot(String name, Long genreId);
}
