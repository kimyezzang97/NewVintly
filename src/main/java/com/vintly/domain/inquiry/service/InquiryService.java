package com.vintly.domain.inquiry.service;

import com.vintly.domain.img.service.ImgService;
import com.vintly.domain.img.service.ImgTransactionHelper;
import com.vintly.domain.inquiry.InquiryCategory;
import com.vintly.domain.inquiry.dto.InquiryInfo;
import com.vintly.domain.inquiry.entity.Inquiry;
import com.vintly.domain.inquiry.entity.InquiryImg;
import com.vintly.domain.inquiry.repo.InquiryRepository;
import com.vintly.domain.member.entity.Member;
import com.vintly.domain.member.repo.MemberRepository;
import com.vintly.interfaces.member.MemberException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class InquiryService {

    public static final int MAX_IMAGE_COUNT = 3;

    private final InquiryRepository inquiryRepository;
    private final MemberRepository memberRepository;
    private final ImgService imgService;

    @Transactional(rollbackFor = Exception.class)
    public Long create(
            Long memberId,
            InquiryCategory category,
            String title,
            String content,
            List<MultipartFile> images
    ) {
        List<MultipartFile> files = filterNonEmpty(images);
        if (files.size() > MAX_IMAGE_COUNT) {
            throw new IllegalArgumentException("첨부 이미지는 최대 " + MAX_IMAGE_COUNT + "장까지 업로드할 수 있습니다.");
        }

        Member member = memberRepository.findById(memberId)
                .orElseThrow(MemberException.MemberNotFoundException::new);

        List<String> uploadedUrls = List.of();
        if (!files.isEmpty()) {
            uploadedUrls = imgService.uploadImgList(files, "inquiry");
            ImgTransactionHelper.deleteOnRollback(imgService, uploadedUrls);
        }

        Inquiry saved = inquiryRepository.save(
                Inquiry.create(member, category, title, content)
        );

        if (!uploadedUrls.isEmpty()) {
            List<InquiryImg> imgEntities = new ArrayList<>(uploadedUrls.size());
            for (int i = 0; i < uploadedUrls.size(); i++) {
                imgEntities.add(InquiryImg.create(saved, uploadedUrls.get(i), i));
            }
            inquiryRepository.saveImages(imgEntities);
        }

        return saved.getInquiryId();
    }

    @Transactional(readOnly = true)
    public List<InquiryInfo.MyItem> findMyInquiries(Long memberId) {
        List<Inquiry> inquiries = inquiryRepository.findByMemberIdOrderByIdDesc(memberId);
        if (inquiries.isEmpty()) {
            return List.of();
        }
        List<Long> inquiryIds = inquiries.stream()
                .map(Inquiry::getInquiryId)
                .toList();
        Map<Long, List<InquiryInfo.Image>> imagesMap = inquiryRepository.findImagesByInquiryIds(inquiryIds);

        return inquiries.stream()
                .map(inq -> new InquiryInfo.MyItem(
                        inq.getInquiryId(),
                        inq.getCategory(),
                        inq.getTitle(),
                        inq.getContent(),
                        inq.getStatus(),
                        inq.getAdminReply(),
                        inq.getAnsweredAt(),
                        inq.getCreatedAt(),
                        imagesMap.getOrDefault(inq.getInquiryId(), List.of())
                ))
                .toList();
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
