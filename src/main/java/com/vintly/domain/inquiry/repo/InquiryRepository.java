package com.vintly.domain.inquiry.repo;

import com.vintly.domain.inquiry.InquiryCategory;
import com.vintly.domain.inquiry.InquiryStatus;
import com.vintly.domain.inquiry.dto.InquiryInfo;
import com.vintly.domain.inquiry.entity.Inquiry;
import com.vintly.domain.inquiry.entity.InquiryImg;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface InquiryRepository {

    Inquiry save(Inquiry inquiry);

    List<InquiryImg> saveImages(List<InquiryImg> images);

    Optional<Inquiry> findById(Long inquiryId);

    List<Inquiry> findByMemberIdOrderByIdDesc(Long memberId);

    List<InquiryInfo.Image> findImagesByInquiryId(Long inquiryId);

    Map<Long, List<InquiryInfo.Image>> findImagesByInquiryIds(Collection<Long> inquiryIds);

    Page<InquiryInfo.AdminSummary> findAdminInquiries(
            InquiryStatus status,
            InquiryCategory category,
            String keyword,
            Pageable pageable
    );

    Optional<InquiryInfo.AdminSummary> findAdminInquiryById(Long inquiryId);

    long countByStatus(InquiryStatus status);
}
