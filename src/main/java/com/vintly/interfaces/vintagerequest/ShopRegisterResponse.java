package com.vintly.interfaces.vintagerequest;

import io.swagger.v3.oas.annotations.media.Schema;

public class ShopRegisterResponse {

    public record Create(
            @Schema(description = "접수된 매장 등록 요청 ID")
            Long requestId
    ) {}
}
