package com.vintly.infra.vintage;

import com.querydsl.core.types.Projections;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.jpa.impl.JPAQuery;
import com.querydsl.jpa.impl.JPAQueryFactory;
import com.vintly.domain.vintage.dto.VintageInfo;
import com.vintly.domain.vintage.entity.Vintage;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.support.PageableExecutionUtils;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Optional;

import static com.vintly.domain.member.entity.QMember.member;
import static com.vintly.domain.vintage.entity.QVintage.vintage;
import static com.vintly.domain.vintagecomment.entity.QVintageComment.vintageComment;
import static com.vintly.domain.vintageimg.entity.QVintageImg.vintageImg;
import static com.vintly.domain.vintagelike.entity.QVintageLike.vintageLike;

@Repository
@RequiredArgsConstructor
public class VintageQueryDslRepository {

    private final JPAQueryFactory queryFactory;

    // 빈티지 매장 리스트 조회
    public List<VintageInfo.Vintage> getAllVintageList() {
        return queryFactory
                .select(Projections.constructor(
                        VintageInfo.Vintage.class,
                        vintage.vintageId,
                        vintage.name,
                        vintage.state,
                        vintage.district,
                        vintage.detailAddr,
                        vintage.lat,
                        vintage.lon,
                        vintageImg.imgPath
                ))
                .from(vintage)
                .leftJoin(vintageImg)
                .on(
                        vintageImg.vintage.vintageId.eq(vintage.vintageId)
                                .and(vintageImg.vintageImgId.eq(vintage.vintageImageId))
                )
                .fetch();
    }

    // 빈티지 매장 기본 정보 (단일 엔티티) 조회
    public Optional<Vintage> findBasicInfoById(Long vintageId) {
        return Optional.ofNullable(
                queryFactory
                        .selectFrom(vintage)
                        .where(vintage.vintageId.eq(vintageId))
                        .fetchOne()
        );
    }

    public List<VintageInfo.Vintage> findByLocation(String state, String district){
        return queryFactory
                .select(Projections.constructor(
                        VintageInfo.Vintage.class,
                        vintage.vintageId,
                        vintage.name,
                        vintage.state,
                        vintage.district,
                        vintage.detailAddr,
                        vintage.lat,
                        vintage.lon,
                        vintageImg.imgPath
                ))
                .from(vintage)
                .leftJoin(vintageImg)
                .on(
                        vintageImg.vintage.vintageId.eq(vintage.vintageId)
                                .and(vintageImg.vintageImgId.eq(vintage.vintageImageId))
                )
                .where(
                        eqState(state),
                        eqDistrict(district)
                )
                .fetch();
    }

    public Page<VintageInfo.AdminSummary> findAdminVintages(
            String keyword,
            String state,
            String district,
            Pageable pageable
    ) {
        List<VintageInfo.AdminSummary> content = queryFactory
                .select(Projections.constructor(
                        VintageInfo.AdminSummary.class,
                        vintage.vintageId,
                        vintage.name,
                        vintage.state,
                        vintage.district,
                        vintage.detailAddr,
                        vintage.lat,
                        vintage.lon,
                        vintageImg.imgPath,
                        vintage.createdAt
                ))
                .from(vintage)
                .leftJoin(vintageImg)
                .on(
                        vintageImg.vintage.vintageId.eq(vintage.vintageId)
                                .and(vintageImg.vintageImgId.eq(vintage.vintageImageId))
                )
                .where(
                        eqState(state),
                        containsDistrict(district),
                        containsKeyword(keyword)
                )
                .orderBy(vintage.vintageId.desc())
                .offset(pageable.getOffset())
                .limit(pageable.getPageSize())
                .fetch();

        JPAQuery<Long> countQuery = queryFactory
                .select(vintage.count())
                .from(vintage)
                .where(
                        eqState(state),
                        containsDistrict(district),
                        containsKeyword(keyword)
                );

        return PageableExecutionUtils.getPage(content, pageable, countQuery::fetchOne);
    }

    public List<String> findDistinctStates() {
        return queryFactory
                .select(vintage.state)
                .distinct()
                .from(vintage)
                .where(vintage.state.isNotNull().and(vintage.state.ne("")))
                .orderBy(vintage.state.asc())
                .fetch();
    }

    private BooleanExpression eqState(String state) {
        return StringUtils.hasText(state) ? vintage.state.eq(state.trim()) : null;
    }

    private BooleanExpression eqDistrict(String district) {
        return StringUtils.hasText(district) ? vintage.district.eq(district) : null;
    }

    private BooleanExpression containsDistrict(String district) {
        return StringUtils.hasText(district) ? vintage.district.containsIgnoreCase(district.trim()) : null;
    }

    private BooleanExpression containsKeyword(String keyword) {
        if (!StringUtils.hasText(keyword)) return null;
        String trimmed = keyword.trim();
        return vintage.name.containsIgnoreCase(trimmed)
                .or(vintage.state.containsIgnoreCase(trimmed))
                .or(vintage.district.containsIgnoreCase(trimmed))
                .or(vintage.detailAddr.containsIgnoreCase(trimmed));
    }

}
