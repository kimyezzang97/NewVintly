package com.vintly.domain.vintagerequest.service;

import com.vintly.domain.genre.service.GenreService;
import com.vintly.domain.img.service.ImgService;
import com.vintly.domain.img.service.ImgTransactionHelper;
import com.vintly.domain.member.entity.Member;
import com.vintly.domain.member.repo.MemberRepository;
import com.vintly.domain.vintagerequest.entity.VintageRegisterRequest;
import com.vintly.domain.vintagerequest.entity.VintageRegisterRequestImg;
import com.vintly.domain.vintagerequest.repo.VintageRegisterRequestRepository;
import com.vintly.interfaces.member.MemberException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class VintageRegisterRequestService {

    public static final int MAX_IMAGE_COUNT = 10;

    private final VintageRegisterRequestRepository requestRepository;
    private final MemberRepository memberRepository;
    private final ImgService imgService;
    private final GenreService genreService;

    @Transactional(rollbackFor = Exception.class)
    public Long create(
            Long requesterId,
            String shopName,
            String address,
            String instagram,
            String ownerName,
            String contact,
            boolean privacyAgreed,
            List<MultipartFile> images,
            MultipartFile ownershipProofImage
    ) {
        return create(requesterId, shopName, address, instagram, ownerName, contact,
                privacyAgreed, images, ownershipProofImage, null);
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(
            Long requesterId,
            String shopName,
            String address,
            String instagram,
            String ownerName,
            String contact,
            boolean privacyAgreed,
            List<MultipartFile> images,
            MultipartFile ownershipProofImage,
            List<Long> genreIds
    ) {
        List<MultipartFile> shopFiles = filterNonEmpty(images);
        if (shopFiles.isEmpty()) {
            throw new IllegalArgumentException("매장 사진은 최소 1장 이상 첨부해주세요.");
        }
        if (shopFiles.size() > MAX_IMAGE_COUNT) {
            throw new IllegalArgumentException("매장 사진은 최대 " + MAX_IMAGE_COUNT + "장까지 첨부 가능합니다.");
        }

        Member requester = memberRepository.findById(requesterId)
                .orElseThrow(MemberException.MemberNotFoundException::new);

        List<String> uploadedShopUrls = imgService.uploadImgList(shopFiles, "vintage-request");
        ImgTransactionHelper.deleteOnRollback(imgService, uploadedShopUrls);

        String ownershipProofUrl = null;
        if (ownershipProofImage != null && !ownershipProofImage.isEmpty()) {
            List<String> uploadedProofUrls = imgService.uploadImgList(
                    List.of(ownershipProofImage), "vintage-request-proof");
            ImgTransactionHelper.deleteOnRollback(imgService, uploadedProofUrls);
            if (!uploadedProofUrls.isEmpty()) {
                ownershipProofUrl = uploadedProofUrls.get(0);
            }
        }

        VintageRegisterRequest saved = requestRepository.save(
                VintageRegisterRequest.create(
                        requester,
                        shopName,
                        address,
                        instagram,
                        ownerName,
                        contact,
                        privacyAgreed,
                        ownershipProofUrl
                )
        );

        List<VintageRegisterRequestImg> imgEntities = new ArrayList<>(uploadedShopUrls.size());
        for (int i = 0; i < uploadedShopUrls.size(); i++) {
            imgEntities.add(VintageRegisterRequestImg.create(saved, uploadedShopUrls.get(i), i));
        }
        requestRepository.saveImages(imgEntities);

        if (genreIds != null && !genreIds.isEmpty()) {
            genreService.saveRequestGenres(saved, genreIds);
        }

        return saved.getRequestId();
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
