package com.vintly.infra.config.swagger.api;

import com.vintly.interfaces.presentation.ApiResponse;
import com.vintly.interfaces.vintagerequest.ShopRegisterRequest;
import com.vintly.interfaces.vintagerequest.ShopRegisterResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.RequestBody;

@Tag(name = "VintageRegisterRequest", description = "빈티지 매장 등록 요청 API")
public interface SwaggerVintageRequestApi {

    @Operation(
            summary = "빈티지 매장 등록 요청 접수",
            description = "로그인한 사용자가 신규 빈티지 매장 등록을 요청합니다. "
                    + "매장명·주소·대표님 이름·연락처와 개인정보 수집·이용 동의(true)가 필수이며, 인스타그램은 선택입니다.",
            security = @SecurityRequirement(name = "access")
    )
    ApiResponse<ShopRegisterResponse.Create> createRequest(@Valid @RequestBody ShopRegisterRequest.Create req);
}
