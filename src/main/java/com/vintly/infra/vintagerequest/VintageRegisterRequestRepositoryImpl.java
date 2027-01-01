package com.vintly.infra.vintagerequest;

import com.vintly.domain.vintagerequest.VintageRegisterRequestStatus;
import com.vintly.domain.vintagerequest.dto.VintageRegisterRequestInfo;
import com.vintly.domain.vintagerequest.entity.VintageRegisterRequest;
import com.vintly.domain.vintagerequest.entity.VintageRegisterRequestImg;
import com.vintly.domain.vintagerequest.repo.VintageRegisterRequestRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class VintageRegisterRequestRepositoryImpl implements VintageRegisterRequestRepository {

    private final VintageRegisterRequestJpaRepository jpaRepository;
    private final VintageRegisterRequestImgJpaRepository imgJpaRepository;
    private final VintageRegisterRequestQueryDslRepository queryDslRepository;

    @Override
    public VintageRegisterRequest save(VintageRegisterRequest request) {
        return jpaRepository.save(request);
    }

    @Override
    public List<VintageRegisterRequestImg> saveImages(List<VintageRegisterRequestImg> images) {
        return imgJpaRepository.saveAll(images);
    }

    @Override
    public List<VintageRegisterRequestInfo.Image> findImagesByRequestId(Long requestId) {
        return imgJpaRepository.findByRequestRequestIdOrderBySortOrderAscRequestImgIdAsc(requestId).stream()
                .map(img -> new VintageRegisterRequestInfo.Image(
                        img.getRequestImgId(),
                        img.getImgPath(),
                        img.getSortOrder()
                ))
                .toList();
    }

    @Override
    public Optional<VintageRegisterRequest> findById(Long requestId) {
        return jpaRepository.findById(requestId);
    }

    @Override
    public Page<VintageRegisterRequestInfo.AdminSummary> findAdminRequests(
            VintageRegisterRequestStatus status,
            String keyword,
            Pageable pageable
    ) {
        return queryDslRepository.findAdminRequests(status, keyword, pageable);
    }

    @Override
    public Optional<VintageRegisterRequestInfo.AdminSummary> findAdminRequestById(Long requestId) {
        return queryDslRepository.findAdminRequestById(requestId);
    }

    @Override
    public long countByStatus(VintageRegisterRequestStatus status) {
        return jpaRepository.countByStatus(status);
    }

    @Override
    public long countAll() {
        return jpaRepository.count();
    }
}
