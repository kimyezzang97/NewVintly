package com.vintly.domain.inquiry.dto;

import com.vintly.domain.inquiry.InquiryCategory;
import com.vintly.domain.inquiry.InquiryStatus;

import java.time.LocalDateTime;
import java.util.List;

public class InquiryInfo {

    public record Image(
            Long inquiryImgId,
            String imgPath,
            int sortOrder
    ) {}

    public record MyItem(
            Long inquiryId,
            InquiryCategory category,
            String title,
            String content,
            InquiryStatus status,
            String adminReply,
            LocalDateTime answeredAt,
            LocalDateTime createdAt,
            List<Image> images
    ) {}

    public record AdminSummary(
            Long inquiryId,
            Long memberId,
            String memberNickname,
            String memberEmail,
            InquiryCategory category,
            String title,
            String content,
            InquiryStatus status,
            String adminReply,
            LocalDateTime answeredAt,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {}
}
