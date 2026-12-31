package com.vintly.domain.vintagerequest.repo;

import com.vintly.domain.vintagerequest.VintageRegisterRequestStatus;
import com.vintly.domain.vintagerequest.dto.VintageRegisterRequestInfo;
import com.vintly.domain.vintagerequest.entity.VintageRegisterRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.Optional;

public interface VintageRegisterRequestRepository {

    VintageRegisterRequest save(VintageRegisterRequest request);

    Optional<VintageRegisterRequest> findById(Long requestId);

    Page<VintageRegisterRequestInfo.AdminSummary> findAdminRequests(
            VintageRegisterRequestStatus status,
            String keyword,
            Pageable pageable
    );

    Optional<VintageRegisterRequestInfo.AdminSummary> findAdminRequestById(Long requestId);

    long countByStatus(VintageRegisterRequestStatus status);

    long countAll();
}
