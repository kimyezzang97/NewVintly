package com.vintly.interfaces.inquiry;

import com.vintly.domain.inquiry.InquiryCategory;
import com.vintly.domain.inquiry.InquiryStatus;
import com.vintly.domain.inquiry.dto.InquiryInfo;

import java.time.LocalDateTime;
import java.util.List;

public class InquiryResponse {

    public record Create(
            Long inquiryId
    ) {}

    public record Image(
            Long inquiryImgId,
            String imgPath,
            int sortOrder
    ) {
        public static Image from(InquiryInfo.Image info) {
            return new Image(info.inquiryImgId(), info.imgPath(), info.sortOrder());
        }
    }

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
    ) {
        public static MyItem from(InquiryInfo.MyItem info) {
            List<Image> imgs = info.images() != null
                    ? info.images().stream().map(Image::from).toList()
                    : List.of();
            return new MyItem(
                    info.inquiryId(),
                    info.category(),
                    info.title(),
                    info.content(),
                    info.status(),
                    info.adminReply(),
                    info.answeredAt(),
                    info.createdAt(),
                    imgs
            );
        }
    }
}
