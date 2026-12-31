package com.vintly.interfaces.vintagerequest;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class ShopRegisterRequest {

    public record Create(
            @Schema(description = "매장명", example = "밀리언아카이브")
            @NotBlank(message = "매장명을 입력해주세요.")
            @Size(max = 100, message = "매장명은 100자 이하로 입력해주세요.")
            String shopName,

            @Schema(description = "매장 주소", example = "서울 성동구 성수이로 152 2층")
            @NotBlank(message = "주소를 입력해주세요.")
            @Size(max = 255, message = "주소는 255자 이하로 입력해주세요.")
            String address,

            @Schema(description = "인스타그램 계정 또는 URL (선택)", example = "@millionarchive")
            @Size(max = 255, message = "인스타그램 정보는 255자 이하로 입력해주세요.")
            String instagram,

            @Schema(description = "대표님 이름", example = "홍길동")
            @NotBlank(message = "대표님 이름을 입력해주세요.")
            @Size(max = 50, message = "대표님 이름은 50자 이하로 입력해주세요.")
            String ownerName,

            @Schema(description = "연락처", example = "010-1234-5678")
            @NotBlank(message = "연락처를 입력해주세요.")
            @Size(min = 7, max = 30, message = "연락처는 7자 이상 30자 이하로 입력해주세요.")
            String contact,

            @Schema(description = "개인정보 수집·이용 동의 여부 (필수)", example = "true")
            @NotNull(message = "개인정보 수집·이용에 동의해주세요.")
            @AssertTrue(message = "개인정보 수집·이용에 동의해주세요.")
            Boolean privacyAgreed
    ) {}
}
