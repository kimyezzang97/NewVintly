package com.vintly.infra.vintagerequest;

import com.vintly.domain.vintagerequest.VintageRegisterRequestStatus;
import com.vintly.domain.vintagerequest.entity.VintageRegisterRequest;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VintageRegisterRequestJpaRepository extends JpaRepository<VintageRegisterRequest, Long> {

    long countByStatus(VintageRegisterRequestStatus status);
}
