package com.vintly.interfaces.inquiry;

import com.vintly.domain.inquiry.service.InquiryService;
import com.vintly.infra.config.swagger.api.SwaggerInquiryApi;
import com.vintly.infra.util.SecurityUtil;
import com.vintly.interfaces.presentation.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/inquiries")
@RequiredArgsConstructor
@Validated
public class InquiryController implements SwaggerInquiryApi {

    private final InquiryService inquiryService;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<InquiryResponse.Create> createInquiry(@Valid @ModelAttribute InquiryRequest.Create req) {
        Long inquiryId = inquiryService.create(
                SecurityUtil.getCurrentMemberId(),
                req.category(),
                req.title(),
                req.content(),
                req.images()
        );
        return new ApiResponse<>(true, 200, "문의가 정상적으로 접수되었습니다.", new InquiryResponse.Create(inquiryId));
    }

    @GetMapping("/me")
    public ApiResponse<List<InquiryResponse.MyItem>> getMyInquiries() {
        List<InquiryResponse.MyItem> items = inquiryService
                .findMyInquiries(SecurityUtil.getCurrentMemberId())
                .stream()
                .map(InquiryResponse.MyItem::from)
                .toList();
        return new ApiResponse<>(true, 200, "", items);
    }
}
