package com.vintly.infra.genre;

import com.querydsl.core.Tuple;
import com.querydsl.core.types.Projections;
import com.querydsl.jpa.impl.JPAQueryFactory;
import com.vintly.domain.genre.dto.GenreInfo;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import org.springframework.util.CollectionUtils;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.vintly.domain.genre.entity.QGenre.genre;
import static com.vintly.domain.genre.entity.QVintageGenre.vintageGenre;
import static com.vintly.domain.genre.entity.QVintageRegisterRequestGenre.vintageRegisterRequestGenre;

@Repository
@RequiredArgsConstructor
public class GenreQueryDslRepository {

    private final JPAQueryFactory queryFactory;

    public List<GenreInfo.AdminSummary> findAdminGenreSummaries() {
        return queryFactory
                .select(Projections.constructor(
                        GenreInfo.AdminSummary.class,
                        genre.genreId,
                        genre.name,
                        genre.sortOrder,
                        vintageGenre.vintageGenreId.countDistinct()
                ))
                .from(genre)
                .leftJoin(vintageGenre).on(vintageGenre.genre.genreId.eq(genre.genreId))
                .groupBy(genre.genreId, genre.name, genre.sortOrder)
                .orderBy(genre.sortOrder.asc(), genre.genreId.asc())
                .fetch();
    }

    public Map<Long, List<GenreInfo.Item>> findGenresByVintageIds(Collection<Long> vintageIds) {
        if (CollectionUtils.isEmpty(vintageIds)) {
            return Collections.emptyMap();
        }

        List<Tuple> rows = queryFactory
                .select(
                        vintageGenre.vintage.vintageId,
                        genre.genreId,
                        genre.name,
                        genre.sortOrder
                )
                .from(vintageGenre)
                .join(vintageGenre.genre, genre)
                .where(vintageGenre.vintage.vintageId.in(vintageIds))
                .orderBy(genre.sortOrder.asc(), genre.genreId.asc())
                .fetch();

        Map<Long, List<GenreInfo.Item>> result = new LinkedHashMap<>();
        for (Tuple row : rows) {
            Long vintageId = row.get(vintageGenre.vintage.vintageId);
            Long genreId = row.get(genre.genreId);
            String name = row.get(genre.name);
            Integer sortOrder = row.get(genre.sortOrder);
            if (vintageId == null || genreId == null) continue;
            result.computeIfAbsent(vintageId, k -> new ArrayList<>())
                    .add(new GenreInfo.Item(genreId, name, sortOrder != null ? sortOrder : 0));
        }
        return result;
    }

    public Map<Long, List<GenreInfo.Item>> findGenresByRequestIds(Collection<Long> requestIds) {
        if (CollectionUtils.isEmpty(requestIds)) {
            return Collections.emptyMap();
        }

        List<Tuple> rows = queryFactory
                .select(
                        vintageRegisterRequestGenre.request.requestId,
                        genre.genreId,
                        genre.name,
                        genre.sortOrder
                )
                .from(vintageRegisterRequestGenre)
                .join(vintageRegisterRequestGenre.genre, genre)
                .where(vintageRegisterRequestGenre.request.requestId.in(requestIds))
                .orderBy(genre.sortOrder.asc(), genre.genreId.asc())
                .fetch();

        Map<Long, List<GenreInfo.Item>> result = new LinkedHashMap<>();
        for (Tuple row : rows) {
            Long requestId = row.get(vintageRegisterRequestGenre.request.requestId);
            Long genreId = row.get(genre.genreId);
            String name = row.get(genre.name);
            Integer sortOrder = row.get(genre.sortOrder);
            if (requestId == null || genreId == null) continue;
            result.computeIfAbsent(requestId, k -> new ArrayList<>())
                    .add(new GenreInfo.Item(genreId, name, sortOrder != null ? sortOrder : 0));
        }
        return result;
    }
}
