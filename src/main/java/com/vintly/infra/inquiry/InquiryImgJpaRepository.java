package com.vintly.infra.inquiry;

import com.vintly.domain.inquiry.entity.InquiryImg;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface InquiryImgJpaRepository extends JpaRepository<InquiryImg, Long> {

    List<InquiryImg> findByInquiry_InquiryIdOrderBySortOrderAscInquiryImgIdAsc(Long inquiryId);

    List<InquiryImg> findByInquiry_InquiryIdInOrderByInquiry_InquiryIdAscSortOrderAscInquiryImgIdAsc(
            Collection<Long> inquiryIds
    );
}
