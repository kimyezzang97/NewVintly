package com.vintly.interfaces.vintagerequest;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public class ShopRegisterRequest {

    public record Create(
            @Schema(description = "매장명", example = "라이저버브")
            @NotBlank(message = "매장명을 입력해주세요.")
            @Size(max = 100, message = "매장명은 100자 이하로 입력해주세요.")
            String shopName,

            @Schema(description = "매장 주소", example = "서울 마포구 월드컵로11길 44 1층")
            @NotBlank(message = "주소를 입력해주세요.")
            @Size(max = 255, message = "주소는 255자 이하로 입력해주세요.")
            String address,

            @Schema(description = "인스타그램 계정 또는 URL (선택)", example = "@riseabove_kr")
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
            Boolean privacyAgreed,

            @Schema(description = "매장 사진 (필수, 1~10장)")
            @NotNull(message = "매장 사진은 최소 1장 이상 첨부해주세요.")
            @Size(min = 1, max = 10, message = "매장 사진은 1장 이상 10장 이하만 업로드 가능합니다.")
            List<MultipartFile> images,

            @Schema(description = "대표 소유 확인 사진 (선택, 1장 — 사업자등록증·명함·매장 인증 사진 등)")
            MultipartFile ownershipProofImage,

            @Schema(description = "매장 장르 ID 목록 (선택, 최대 3개)")
            @Size(max = 3, message = "장르는 최대 3개까지 선택할 수 있습니다.")
            List<Long> genreIds
    ) {}
}
