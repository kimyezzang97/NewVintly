package com.vintly.domain.vintagerequest.repo;

import com.vintly.domain.vintagerequest.VintageRegisterRequestStatus;
import com.vintly.domain.vintagerequest.dto.VintageRegisterRequestInfo;
import com.vintly.domain.vintagerequest.entity.VintageRegisterRequest;
import com.vintly.domain.vintagerequest.entity.VintageRegisterRequestImg;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;

public interface VintageRegisterRequestRepository {

    VintageRegisterRequest save(VintageRegisterRequest request);

    List<VintageRegisterRequestImg> saveImages(List<VintageRegisterRequestImg> images);

    List<VintageRegisterRequestInfo.Image> findImagesByRequestId(Long requestId);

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
