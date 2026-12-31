package com.vintly.infra.vintagerequest;

import com.vintly.domain.vintagerequest.entity.VintageRegisterRequestImg;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface VintageRegisterRequestImgJpaRepository extends JpaRepository<VintageRegisterRequestImg, Long> {

    List<VintageRegisterRequestImg> findByRequestRequestIdOrderBySortOrderAscRequestImgIdAsc(Long requestId);
}
