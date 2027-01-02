package com.vintly.infra.genre;

import com.vintly.domain.genre.entity.VintageRegisterRequestGenre;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface VintageRegisterRequestGenreJpaRepository extends JpaRepository<VintageRegisterRequestGenre, Long> {

    @Modifying(flushAutomatically = true)
    @Query("DELETE FROM vintageRegisterRequestGenre rg WHERE rg.genre.genreId = :genreId")
    void deleteAllByGenreId(@Param("genreId") Long genreId);
}
