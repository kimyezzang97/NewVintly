package com.vintly.interfaces.vintagerequest;

import com.vintly.domain.vintagerequest.service.VintageRegisterRequestService;
import com.vintly.infra.config.swagger.api.SwaggerVintageRequestApi;
import com.vintly.infra.util.SecurityUtil;
import com.vintly.interfaces.presentation.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/vintage-requests")
@RequiredArgsConstructor
@Validated
public class ShopRegisterRequestController implements SwaggerVintageRequestApi {

    private final VintageRegisterRequestService requestService;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<ShopRegisterResponse.Create> createRequest(@Valid @ModelAttribute ShopRegisterRequest.Create req) {
        Long requestId = requestService.create(
                SecurityUtil.getCurrentMemberId(),
                req.shopName(),
                req.address(),
                req.instagram(),
                req.ownerName(),
                req.contact(),
                Boolean.TRUE.equals(req.privacyAgreed()),
                req.images(),
                req.ownershipProofImage(),
                req.genreIds()
        );

        return new ApiResponse<>(true, 200, "매장 등록 요청이 접수되었습니다.", new ShopRegisterResponse.Create(requestId));
    }
}
