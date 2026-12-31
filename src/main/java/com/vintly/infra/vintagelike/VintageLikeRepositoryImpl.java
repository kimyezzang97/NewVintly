package com.vintly.infra.vintagelike;

import com.vintly.domain.member.entity.Member;
import com.vintly.domain.vintage.entity.Vintage;
import com.vintly.domain.vintagelike.entity.VintageLike;
import com.vintly.domain.vintagelike.repo.VintageLikeRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class VintageLikeRepositoryImpl implements VintageLikeRepository {

    private final VintageLikeJpaRepository jpaRepository;
    private final VintageLikeQueryDslRepository dslRepository;

    public VintageLikeRepositoryImpl(VintageLikeJpaRepository jpaRepository, VintageLikeQueryDslRepository dslRepository) {
        this.jpaRepository = jpaRepository;
        this.dslRepository = dslRepository;
    }

    // 빈티지 매장의 좋아요 수 조회
    @Override
    public int countLikesByVintageId(Long vintageId) {
        return dslRepository.countLikesByVintageId(vintageId);
    }

    // 해당 사용자가 해당 빈티지 매장을 좋아요 했는지 여부 조회
    @Override
    public boolean existsLikeByVintageIdAndMemberId(Long vintageId, Long memberId) {
        return dslRepository.existsLikeByVintageIdAndMemberId(vintageId, memberId);
    }

    // 해당 사용자가 좋아요한 빈티지 매장 ID 목록 조회
    @Override
    public List<Long> findLikedVintageIdsByMemberId(Long memberId) {
        return dslRepository.findLikedVintageIdsByMemberId(memberId);
    }

    @Override
    public void deleteAllLikesByVintage(Vintage vintage) {
        jpaRepository.deleteAllByVintage(vintage);
    }

    @Override
    public void save(VintageLike vintageLike) {
        jpaRepository.save(vintageLike);
    }

    @Override
    public void insertIgnore(Long vintageId, Long memberId) {
        jpaRepository.insertIgnore(vintageId, memberId);
    }

    @Override
    public long deleteByVintageAndMember(Vintage vintage, Member member) {
        return jpaRepository.deleteByVintageAndMember(vintage, member);
    }

    @Override
    public void deleteAllByMember(Member member) {
        jpaRepository.deleteAllByMember(member);
    }
}
