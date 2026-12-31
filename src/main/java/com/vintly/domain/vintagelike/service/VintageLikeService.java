package com.vintly.domain.vintagelike.service;

import com.vintly.domain.member.entity.Member;
import com.vintly.domain.member.repo.MemberRepository;
import com.vintly.domain.vintage.entity.Vintage;
import com.vintly.domain.vintage.repo.VintageRepository;
import com.vintly.domain.vintagelike.repo.VintageLikeRepository;
import com.vintly.infra.util.SecurityUtil;
import com.vintly.interfaces.member.MemberException;
import com.vintly.interfaces.vintagelike.VintageLikeResponse;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class VintageLikeService {

    private final VintageLikeRepository vintageLikeRepository;
    private final VintageRepository vintageRepository;
    private final MemberRepository memberRepository;

    // 해당 빈티지 매장의 좋아요 수 카운트
    @Transactional(readOnly = true)
    public int countLikesByVintageId(Long vintageId) {
        return vintageLikeRepository.countLikesByVintageId(vintageId);
    }

    // 특정 유저가 해당 매장에 좋아요를 눌렀는지 여부 확인
    @Transactional(readOnly = true)
    public boolean existsLikeByVintageIdAndMemberId(Long vintageId, Long memberId){
        return vintageLikeRepository.existsLikeByVintageIdAndMemberId(vintageId, memberId);
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteAllLikesByVintage(Vintage vintage){
        vintageLikeRepository.deleteAllLikesByVintage(vintage);
    }

    @Transactional(rollbackFor = Exception.class)
    public VintageLikeResponse.VintageLike like(Long vintageId) {
        Long memberId = SecurityUtil.getCurrentMemberId();

        vintageRepository.findBasicInfoById(vintageId)
                .orElseThrow(() -> new EntityNotFoundException("해당 빈티지 매장을 찾을 수 없습니다."));
        memberRepository.findById(memberId)
                .orElseThrow(MemberException.MemberNotFoundException::new);

        // INSERT IGNORE로 동시 중복 좋아요 요청도 rollback-only 오염 없이 멱등 처리한다.
        vintageLikeRepository.insertIgnore(vintageId, memberId);

        long count = vintageLikeRepository.countLikesByVintageId(vintageId);
        return new VintageLikeResponse.VintageLike(true, count);
    }

    @Transactional(rollbackFor = Exception.class)
    public VintageLikeResponse.VintageLike unlike(Long vintageId) {
        Vintage vintage = vintageRepository.findBasicInfoById(vintageId)
                .orElseThrow(() -> new EntityNotFoundException("해당 빈티지 매장을 찾을 수 없습니다."));
        Member member = memberRepository.findById(SecurityUtil.getCurrentMemberId())
                .orElseThrow(MemberException.MemberNotFoundException::new);

        vintageLikeRepository.deleteByVintageAndMember(vintage, member);

        long count = vintageLikeRepository.countLikesByVintageId(vintageId);
        return new VintageLikeResponse.VintageLike(false, count);
    }

    @Transactional(readOnly = true)
    public VintageLikeResponse.VintageLike getStatus(Long vintageId) {
        boolean liked = vintageLikeRepository.existsLikeByVintageIdAndMemberId(vintageId, SecurityUtil.getCurrentMemberId());
        long count = vintageLikeRepository.countLikesByVintageId(vintageId);

        return new VintageLikeResponse.VintageLike(liked, count);
    }

    // 로그인 사용자가 좋아요한 빈티지 매장 ID 목록 조회
    @Transactional(readOnly = true)
    public List<Long> getMyLikedVintageIds() {
        return vintageLikeRepository.findLikedVintageIdsByMemberId(SecurityUtil.getCurrentMemberId());
    }
}
