package com.vintly.application.vintage;

import com.vintly.domain.block.service.MemberBlockService;
import com.vintly.domain.genre.dto.GenreInfo;
import com.vintly.domain.genre.service.GenreService;
import com.vintly.domain.img.service.ImgService;
import com.vintly.domain.img.service.ImgTransactionHelper;
import com.vintly.domain.member.entity.Member;
import com.vintly.domain.member.repo.MemberRepository;
import com.vintly.domain.member.service.CustomUserDetails;
import com.vintly.domain.member.service.MemberService;
import com.vintly.domain.vintage.dto.VintageInfo;
import com.vintly.domain.vintage.entity.Vintage;
import com.vintly.domain.vintage.repo.VintageRepository;
import com.vintly.domain.vintage.service.VintageService;
import com.vintly.domain.vintagecomment.service.VintageCommentService;
import com.vintly.domain.vintageimg.entity.VintageImg;
import com.vintly.domain.vintageimg.repo.VintageImgRepository;
import com.vintly.domain.vintageimg.service.VintageImgService;
import com.vintly.domain.vintagelike.repo.VintageLikeRepository;
import com.vintly.domain.vintagelike.service.VintageLikeService;
import com.vintly.infra.util.SecurityUtil;
import com.vintly.interfaces.vintage.VintageException;
import com.vintly.interfaces.vintage.VintageRequest;
import com.vintly.interfaces.vintage.VintageResponse;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;


@Component
@Slf4j
@RequiredArgsConstructor
public class VintageFacade {

    private static final int MAX_IMAGE_COUNT = 10;

    private final ImgService imgService;
    private final VintageLikeService vintageLikeService;
    private final VintageImgService vintageImgService;
    private final VintageCommentService vintageCommentService;
    private final VintageService vintageService;
    private final GenreService genreService;
    private final MemberService memberService;
    private final MemberBlockService memberBlockService;



    // 빈티지 매장 등록
    @CacheEvict(cacheNames = GenreService.VINTAGE_LIST_CACHE, allEntries = true)
    @Transactional(rollbackFor = Exception.class)
    public void createVintage(VintageRequest.CreateVintage createVintage) {
        List<MultipartFile> files = filterNonEmpty(createVintage.images());
        if (files.isEmpty()) {
            throw new IllegalArgumentException("이미지는 1장 이상 업로드해야 합니다.");
        }
        if (files.size() > MAX_IMAGE_COUNT) {
            throw new IllegalArgumentException("이미지는 최대 " + MAX_IMAGE_COUNT + "장까지 업로드 가능합니다.");
        }

        try {
            // 모든 이미지 업로드 (롤백 시 보상 삭제 등록)
            List<String> imgUrls = imgService.uploadImgList(files, "vintage");
            ImgTransactionHelper.deleteOnRollback(imgService, imgUrls);

            // Vintage 매장 생성 - 대표 이미지 ID는 저장 후 가져옴
            Vintage vintage = vintageService.createVintage(createVintage);

            // 장르 매핑 저장 (선택)
            if (createVintage.genreIds() != null && !createVintage.genreIds().isEmpty()) {
                genreService.replaceVintageGenres(vintage, createVintage.genreIds());
            }

            // 이미지 엔티티 생성
            List<VintageImg> vintageImgList = vintageImgService.saveImgList(imgUrls, vintage);

            // 대표 이미지 등록
            vintage.updateThumbnail(vintageImgList.get(0).getVintageImgId());

        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            log.error("빈티지 매장 등록 중 오류 발생", e);
            throw new VintageException.VintageCreateException(e);
        }
    }


    // 빈티지 매장 상세 조회
    @Transactional(readOnly = true)
    public VintageResponse.Vintage getVintage(Long vintageId) {
        // 1. 기본 정보 조회 (엔티티)
        Vintage vintage = vintageService.findBasicInfoById(vintageId)
                .orElseThrow(() -> new EntityNotFoundException("해당 빈티지 매장을 찾을 수 없습니다."));

        // 2. 이미지 리스트 조회
        List<VintageInfo.Image> imgList = vintageImgService.findImgListByVintageId(vintageId);

        // 3. 좋아요 수 조회
        int likeCount = vintageLikeService.countLikesByVintageId(vintageId);

        // 4. 사용자 좋아요 여부 확인 (비로그인 시 null → liked=false)
        Long memberId = SecurityUtil.findCurrentEmail()
                .flatMap(memberService::findByEmail)
                .map(Member::getMemberId)
                .orElse(null);

        boolean liked = false;
        if (memberId != null) {
            liked = vintageLikeService.existsLikeByVintageIdAndMemberId(vintageId, memberId);
        }

        // 5. 댓글 리스트 조회 (비로그인이면 차단 목록이 없으므로 필터가 붙지 않는다)
        List<Long> blockedIds = memberId != null
                ? memberBlockService.findBlockedIds(memberId)
                : List.of();
        List<VintageInfo.Comment> result  = vintageCommentService.findCommentsByVintageId(vintageId, blockedIds);

        // 5-1. 장르 리스트 조회
        List<GenreInfo.Item> genres = genreService.findGenresByVintageId(vintageId);

        // 6. 내부 전용 DTO → 응답용 DTO로 매핑 후 반환
        VintageInfo.VintageDetail detail = new VintageInfo.VintageDetail(
                vintage.getVintageId(),
                vintage.getName(),
                vintage.getState(),
                vintage.getDistrict(),
                vintage.getDetailAddr(),
                vintage.getLat(),
                vintage.getLon(),
                vintage.getInstagram(),
                genres,
                imgList,
                likeCount,
                liked,
                result
        );

        return VintageResponse.Vintage.from(detail);
    }

    // 로그인 사용자가 좋아요한 빈티지 매장 ID 목록 조회
    @Transactional(readOnly = true)
    public List<Long> getMyLikedVintageIds() {
        return vintageLikeService.getMyLikedVintageIds();
    }

    // 빈티지 매장 수정
    @CacheEvict(cacheNames = GenreService.VINTAGE_LIST_CACHE, allEntries = true)
    @Transactional(rollbackFor = Exception.class)
    public void updateVintage(Long vintageId, VintageRequest.UpdateVintage request) {
        Vintage vintage = vintageService.findBasicInfoById(vintageId)
                .orElseThrow(() -> new EntityNotFoundException("해당 빈티지 매장을 찾을 수 없습니다."));

        // 1. 기본 정보 수정 (null 필드는 기존 값 유지, instagram 빈 문자열은 삭제)
        vintage.updateInfo(
                request.name(),
                request.state(),
                request.district(),
                request.detailAddr(),
                request.lat(),
                request.lon(),
                request.instagram()
        );

        if (request.genreIds() != null) {
            genreService.replaceVintageGenres(vintage, request.genreIds());
        }

        updateVintageImg(vintage, request);
    }

    // 빈티지 매장 이미지 수정(DB, 스토리지)
    private void updateVintageImg(Vintage vintage, VintageRequest.UpdateVintage request) {
        // 삭제하지 않고 남기기로 한 이미지 리스트
        List<Long> remainImgList = Optional.ofNullable(request.remainImageIdList()).orElse(List.of());
        List<MultipartFile> newImages = filterNonEmpty(request.imgList());

        // 기존 이미지 조회
        List<VintageImg> existingImgList = vintageImgService.findImgEntityListByVintage(vintage);

        List<VintageImg> remainingImgs = existingImgList.stream()
                .filter(img -> remainImgList.contains(img.getVintageImgId()))
                .toList();

        int totalImageCount = remainingImgs.size() + newImages.size();
        if (totalImageCount == 0) {
            throw new IllegalArgumentException("매장 이미지는 최소 1장 이상 유지하거나 등록해야 합니다.");
        }
        if (totalImageCount > MAX_IMAGE_COUNT) {
            throw new IllegalArgumentException("이미지는 최대 " + MAX_IMAGE_COUNT + "장까지 업로드 가능합니다.");
        }

        // 삭제 대상 이미지 선별
        List<VintageImg> toDelete = existingImgList.stream()
                .filter(img -> !remainImgList.contains(img.getVintageImgId()))
                .toList();

        List<String> deleteImgPaths = toDelete.stream()
                .map(VintageImg::getImgPath)
                .toList();

        // DB 삭제 선행
        if (!toDelete.isEmpty()) {
            vintageImgService.deleteAll(toDelete);
        }

        // 새 이미지 업로드 및 저장 (롤백 시 보상 삭제)
        List<VintageImg> savedNewImgs = List.of();
        if (!newImages.isEmpty()) {
            List<String> uploadedImgPathList = imgService.uploadImgList(newImages, "vintage");
            ImgTransactionHelper.deleteOnRollback(imgService, uploadedImgPathList);
            savedNewImgs = vintageImgService.saveImgList(uploadedImgPathList, vintage);
        }

        // 대표 이미지 결정 우선순위:
        // 1) 명시적으로 지정한 thumbnailImgId가 유지 이미지 목록에 있으면 적용
        // 2) 기존 대표 이미지가 유지되고 있으면 그대로 유지
        // 3) 남은 첫 이미지 → 새 첫 이미지 순으로 자동 승격
        Long requestedThumbnailId = request.thumbnailImgId();
        boolean requestedThumbnailKept = requestedThumbnailId != null && remainingImgs.stream()
                .anyMatch(img -> requestedThumbnailId.equals(img.getVintageImgId()));
        if (requestedThumbnailKept) {
            vintage.updateThumbnail(requestedThumbnailId);
        } else {
            Long currentThumbnailId = vintage.getVintageImageId();
            boolean currentThumbnailKept = currentThumbnailId != null && remainingImgs.stream()
                    .anyMatch(img -> currentThumbnailId.equals(img.getVintageImgId()));
            if (!currentThumbnailKept) {
                if (!remainingImgs.isEmpty()) {
                    vintage.updateThumbnail(remainingImgs.get(0).getVintageImgId());
                } else if (!savedNewImgs.isEmpty()) {
                    vintage.updateThumbnail(savedNewImgs.get(0).getVintageImgId());
                }
            }
        }

        // 기존 물리 파일은 DB 커밋 이후에만 삭제
        ImgTransactionHelper.deleteAfterCommit(imgService, deleteImgPaths);
    }

    // 빈티지 매장 삭제
    @CacheEvict(cacheNames = GenreService.VINTAGE_LIST_CACHE, allEntries = true)
    @Transactional(rollbackFor = Exception.class)
    public void deleteVintage(Long vintageId) {
        // 1. 빈티지 조회
        Vintage vintage = vintageService.findBasicInfoById(vintageId)
                .orElseThrow(() -> new EntityNotFoundException("해당 빈티지 매장을 찾을 수 없습니다."));

        // 2. 삭제 대상 이미지 경로 수집
        List<VintageImg> vintageImgList = vintageImgService.findImgEntityListByVintage(vintage);
        List<String> imgPathList = vintageImgList.stream()
                .map(VintageImg::getImgPath)
                .toList();

        // 3. DB 삭제 선행
        vintageCommentService.deleteAllCommentsByVintage(vintage);
        vintageLikeService.deleteAllLikesByVintage(vintage);
        genreService.deleteAllByVintageId(vintageId);
        if (!vintageImgList.isEmpty()) {
            vintageImgService.deleteAll(vintageImgList);
        }
        vintageService.delete(vintage);

        // 4. 물리 파일은 커밋 후 삭제
        ImgTransactionHelper.deleteAfterCommit(imgService, imgPathList);
    }

    private List<MultipartFile> filterNonEmpty(List<MultipartFile> files) {
        if (CollectionUtils.isEmpty(files)) {
            return List.of();
        }
        return files.stream()
                .filter(file -> file != null && !file.isEmpty())
                .toList();
    }

}
