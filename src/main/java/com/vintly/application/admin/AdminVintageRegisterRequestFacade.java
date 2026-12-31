package com.vintly.application.admin;

import com.vintly.domain.vintagerequest.VintageRegisterRequestStatus;
import com.vintly.domain.vintagerequest.dto.VintageRegisterRequestInfo;
import com.vintly.domain.vintagerequest.entity.VintageRegisterRequest;
import com.vintly.domain.vintagerequest.repo.VintageRegisterRequestRepository;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Component
@RequiredArgsConstructor
public class AdminVintageRegisterRequestFacade {

    private final VintageRegisterRequestRepository requestRepository;

    @Transactional(readOnly = true)
    public Page<VintageRegisterRequestInfo.AdminSummary> getRequestPage(
            VintageRegisterRequestStatus status,
            String keyword,
            Pageable pageable
    ) {
        return requestRepository.findAdminRequests(status, keyword, pageable);
    }

    @Transactional(readOnly = true)
    public StatusCounts getStatusCounts() {
        long pending = requestRepository.countByStatus(VintageRegisterRequestStatus.PENDING);
        long approved = requestRepository.countByStatus(VintageRegisterRequestStatus.APPROVED);
        long rejected = requestRepository.countByStatus(VintageRegisterRequestStatus.REJECTED);
        return new StatusCounts(pending + approved + rejected, pending, approved, rejected);
    }

    @Transactional(readOnly = true)
    public AdminRequestDetail getRequestDetail(Long requestId) {
        VintageRegisterRequestInfo.AdminSummary summary = requestRepository.findAdminRequestById(requestId)
                .orElseThrow(() -> new EntityNotFoundException("해당 매장 등록 요청을 찾을 수 없습니다."));
        List<VintageRegisterRequestInfo.Image> images = requestRepository.findImagesByRequestId(requestId);
        return new AdminRequestDetail(summary, images);
    }

    @Transactional(rollbackFor = Exception.class)
    public void approveRequest(Long requestId, String adminMemo) {
        VintageRegisterRequest request = requestRepository.findById(requestId)
                .orElseThrow(() -> new EntityNotFoundException("해당 매장 등록 요청을 찾을 수 없습니다."));
        request.approve(adminMemo);
    }

    @Transactional(rollbackFor = Exception.class)
    public void rejectRequest(Long requestId, String adminMemo) {
        VintageRegisterRequest request = requestRepository.findById(requestId)
                .orElseThrow(() -> new EntityNotFoundException("해당 매장 등록 요청을 찾을 수 없습니다."));
        request.reject(adminMemo);
    }

    public record StatusCounts(
            long total,
            long pending,
            long approved,
            long rejected
    ) {}

    public record AdminRequestDetail(
            VintageRegisterRequestInfo.AdminSummary request,
            List<VintageRegisterRequestInfo.Image> images
    ) {}
}
