package com.vintly.infra.inquiry;

import com.vintly.domain.inquiry.InquiryCategory;
import com.vintly.domain.inquiry.InquiryStatus;
import com.vintly.domain.inquiry.dto.InquiryInfo;
import com.vintly.domain.inquiry.entity.Inquiry;
import com.vintly.domain.inquiry.entity.InquiryImg;
import com.vintly.domain.inquiry.repo.InquiryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class InquiryRepositoryImpl implements InquiryRepository {

    private final InquiryJpaRepository inquiryJpaRepository;
    private final InquiryImgJpaRepository inquiryImgJpaRepository;
    private final InquiryQueryDslRepository inquiryQueryDslRepository;

    @Override
    public Inquiry save(Inquiry inquiry) {
        return inquiryJpaRepository.save(inquiry);
    }

    @Override
    public List<InquiryImg> saveImages(List<InquiryImg> images) {
        if (images == null || images.isEmpty()) {
            return List.of();
        }
        return inquiryImgJpaRepository.saveAll(images);
    }

    @Override
    public Optional<Inquiry> findById(Long inquiryId) {
        return inquiryJpaRepository.findById(inquiryId);
    }

    @Override
    public List<Inquiry> findByMemberIdOrderByIdDesc(Long memberId) {
        return inquiryJpaRepository.findByMember_MemberIdOrderByInquiryIdDesc(memberId);
    }

    @Override
    public List<InquiryInfo.Image> findImagesByInquiryId(Long inquiryId) {
        return inquiryImgJpaRepository.findByInquiry_InquiryIdOrderBySortOrderAscInquiryImgIdAsc(inquiryId)
                .stream()
                .map(img -> new InquiryInfo.Image(img.getInquiryImgId(), img.getImgPath(), img.getSortOrder()))
                .toList();
    }

    @Override
    public Map<Long, List<InquiryInfo.Image>> findImagesByInquiryIds(Collection<Long> inquiryIds) {
        if (inquiryIds == null || inquiryIds.isEmpty()) {
            return Map.of();
        }
        List<InquiryImg> rows = inquiryImgJpaRepository
                .findByInquiry_InquiryIdInOrderByInquiry_InquiryIdAscSortOrderAscInquiryImgIdAsc(inquiryIds);
        Map<Long, List<InquiryInfo.Image>> grouped = new LinkedHashMap<>();
        for (InquiryImg img : rows) {
            Long id = img.getInquiry().getInquiryId();
            grouped.computeIfAbsent(id, k -> new ArrayList<>())
                    .add(new InquiryInfo.Image(img.getInquiryImgId(), img.getImgPath(), img.getSortOrder()));
        }
        return grouped;
    }

    @Override
    public Page<InquiryInfo.AdminSummary> findAdminInquiries(
            InquiryStatus status,
            InquiryCategory category,
            String keyword,
            Pageable pageable
    ) {
        return inquiryQueryDslRepository.findAdminInquiries(status, category, keyword, pageable);
    }

    @Override
    public Optional<InquiryInfo.AdminSummary> findAdminInquiryById(Long inquiryId) {
        return inquiryQueryDslRepository.findAdminInquiryById(inquiryId);
    }

    @Override
    public long countByStatus(InquiryStatus status) {
        return inquiryJpaRepository.countByStatus(status);
    }
}
