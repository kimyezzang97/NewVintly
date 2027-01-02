package com.vintly.infra.inquiry;

import com.vintly.domain.inquiry.InquiryStatus;
import com.vintly.domain.inquiry.entity.Inquiry;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface InquiryJpaRepository extends JpaRepository<Inquiry, Long> {

    List<Inquiry> findByMember_MemberIdOrderByInquiryIdDesc(Long memberId);

    long countByStatus(InquiryStatus status);
}
