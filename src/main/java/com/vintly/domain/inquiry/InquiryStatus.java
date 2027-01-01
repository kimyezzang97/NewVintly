package com.vintly.domain.inquiry;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum InquiryStatus {
    PENDING("접수됨"),
    IN_PROGRESS("확인 중"),
    ANSWERED("답변 완료");

    private final String description;
}
