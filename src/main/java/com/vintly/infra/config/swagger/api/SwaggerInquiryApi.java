package com.vintly.infra.config.swagger.api;

import com.vintly.interfaces.inquiry.InquiryRequest;
import com.vintly.interfaces.inquiry.InquiryResponse;
import com.vintly.interfaces.presentation.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.ModelAttribute;

import java.util.List;

@Tag(name = "Inquiry", description = "1:1 요청 · 문의하기 API")
public interface SwaggerInquiryApi {

    @Operation(
            summary = "1:1 요청 · 문의 등록",
            description = "로그인한 회원이 요청사항 또는 문의사항을 등록합니다. 첨부 이미지는 선택(최대 3장)입니다.",
            security = @SecurityRequirement(name = "access")
    )
    ApiResponse<InquiryResponse.Create> createInquiry(@Valid @ModelAttribute InquiryRequest.Create req);

    @Operation(
            summary = "내 문의 내역 조회",
            description = "로그인한 회원이 본인이 등록한 문의 내역과 처리 상태 및 관리자 답변을 최신순으로 조회합니다.",
            security = @SecurityRequirement(name = "access")
    )
    ApiResponse<List<InquiryResponse.MyItem>> getMyInquiries();
}
