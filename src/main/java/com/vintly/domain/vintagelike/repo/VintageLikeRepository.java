package com.vintly.domain.vintagelike.repo;

import com.vintly.domain.member.entity.Member;
import com.vintly.domain.vintage.entity.Vintage;
import com.vintly.domain.vintageimg.entity.VintageImg;
import com.vintly.domain.vintagelike.entity.VintageLike;

import java.util.List;

public interface VintageLikeRepository {

    // 해당 빈티지 매장의 좋아요 수 카운트
    int countLikesByVintageId(Long vintageId);

    // 특정 유저가 해당 매장에 좋아요를 눌렀는지 여부 확인
    boolean existsLikeByVintageIdAndMemberId(Long vintageId, Long memberId);

    // 특정 유저가 좋아요한 빈티지 매장 ID 목록 조회
    List<Long> findLikedVintageIdsByMemberId(Long memberId);

    void deleteAllLikesByVintage(Vintage vintage);

    void save(VintageLike vintageLike);

    void insertIgnore(Long vintageId, Long memberId);

    long deleteByVintageAndMember(Vintage vintage, Member member);

    // 탈퇴 회원이 누른 좋아요 전체 삭제
    void deleteAllByMember(Member member);
}
