package com.vintly.infra.genre;

import com.vintly.domain.genre.entity.VintageGenre;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface VintageGenreJpaRepository extends JpaRepository<VintageGenre, Long> {

    @Modifying(flushAutomatically = true)
    @Query("DELETE FROM vintageGenre vg WHERE vg.vintage.vintageId = :vintageId")
    void deleteAllByVintageId(@Param("vintageId") Long vintageId);

    @Modifying(flushAutomatically = true)
    @Query("DELETE FROM vintageGenre vg WHERE vg.genre.genreId = :genreId")
    void deleteAllByGenreId(@Param("genreId") Long genreId);
}
