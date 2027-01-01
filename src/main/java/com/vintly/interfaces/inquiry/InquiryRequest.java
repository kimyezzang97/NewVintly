package com.vintly.interfaces.inquiry;

import com.vintly.domain.inquiry.InquiryCategory;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public class InquiryRequest {

    public record Create(
            @Schema(description = "문의 유형 (FEATURE_REQUEST / SHOP_INFO / BUG_REPORT / GENERAL / OTHER)", example = "FEATURE_REQUEST")
            @NotNull(message = "문의 유형을 선택해주세요.")
            InquiryCategory category,

            @Schema(description = "문의 제목", example = "지도에 즐겨찾기 필터를 추가해주세요")
            @NotBlank(message = "제목을 입력해주세요.")
            @Size(max = 100, message = "제목은 100자 이하로 입력해주세요.")
            String title,

            @Schema(description = "문의 내용", example = "관심 매장을 지역별로 모아볼 수 있으면 좋겠습니다.")
            @NotBlank(message = "문의 내용을 입력해주세요.")
            @Size(max = 2000, message = "문의 내용은 2000자 이하로 입력해주세요.")
            String content,

            @Schema(description = "첨부 이미지 (선택, 최대 3장)")
            @Size(max = 3, message = "첨부 이미지는 최대 3장까지 업로드할 수 있습니다.")
            List<MultipartFile> images
    ) {}
}
