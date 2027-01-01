package com.vintly.domain.inquiry;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum InquiryCategory {
    FEATURE_REQUEST("기능 제안 / 요청"),
    SHOP_INFO("매장 정보 수정"),
    BUG_REPORT("오류 / 버그 제보"),
    GENERAL("서비스 이용 문의"),
    OTHER("기타 문의");

    private final String description;
}
