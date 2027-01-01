package com.vintly.application.admin;

import com.vintly.domain.inquiry.InquiryCategory;
import com.vintly.domain.inquiry.InquiryStatus;
import com.vintly.domain.inquiry.dto.InquiryInfo;
import com.vintly.domain.inquiry.entity.Inquiry;
import com.vintly.domain.inquiry.repo.InquiryRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Component
@RequiredArgsConstructor
public class AdminInquiryFacade {

    private final InquiryRepository inquiryRepository;

    @Transactional(readOnly = true)
    public Page<InquiryInfo.AdminSummary> getInquiryPage(
            InquiryStatus status,
            InquiryCategory category,
            String keyword,
            Pageable pageable
    ) {
        return inquiryRepository.findAdminInquiries(status, category, keyword, pageable);
    }

    @Transactional(readOnly = true)
    public StatusCounts getStatusCounts() {
        long pending = inquiryRepository.countByStatus(InquiryStatus.PENDING);
        long inProgress = inquiryRepository.countByStatus(InquiryStatus.IN_PROGRESS);
        long answered = inquiryRepository.countByStatus(InquiryStatus.ANSWERED);
        return new StatusCounts(pending + inProgress + answered, pending, inProgress, answered);
    }

    @Transactional(readOnly = true)
    public AdminInquiryDetail getInquiryDetail(Long inquiryId) {
        InquiryInfo.AdminSummary summary = inquiryRepository.findAdminInquiryById(inquiryId)
                .orElseThrow(() -> new EntityNotFoundException("해당 문의를 찾을 수 없습니다."));
        List<InquiryInfo.Image> images = inquiryRepository.findImagesByInquiryId(inquiryId);
        return new AdminInquiryDetail(summary, images);
    }

    @Transactional(rollbackFor = Exception.class)
    public void markInProgress(Long inquiryId) {
        Inquiry inquiry = inquiryRepository.findById(inquiryId)
                .orElseThrow(() -> new EntityNotFoundException("해당 문의를 찾을 수 없습니다."));
        inquiry.markInProgress();
    }

    @Transactional(rollbackFor = Exception.class)
    public void saveReply(Long inquiryId, String adminReply) {
        Inquiry inquiry = inquiryRepository.findById(inquiryId)
                .orElseThrow(() -> new EntityNotFoundException("해당 문의를 찾을 수 없습니다."));
        inquiry.answer(adminReply);
    }

    public record StatusCounts(
            long total,
            long pending,
            long inProgress,
            long answered
    ) {}

    public record AdminInquiryDetail(
            InquiryInfo.AdminSummary inquiry,
            List<InquiryInfo.Image> images
    ) {}
}
