package com.vintly.domain.vintagerequest.dto;

import com.vintly.domain.vintagerequest.VintageRegisterRequestStatus;

import java.time.LocalDateTime;

public class VintageRegisterRequestInfo {

    public record AdminSummary(
            Long requestId,
            Long requesterId,
            String requesterNickname,
            String requesterEmail,
            String shopName,
            String address,
            String instagram,
            String ownerName,
            String contact,
            String ownershipProofImgPath,
            boolean privacyAgreed,
            LocalDateTime privacyAgreedAt,
            VintageRegisterRequestStatus status,
            String adminMemo,
            LocalDateTime createdAt,
            LocalDateTime updatedAt
    ) {}

    public record Image(
            Long requestImgId,
            String imgPath,
            int sortOrder
    ) {}
}
