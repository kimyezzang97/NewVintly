package com.vintly.interfaces.vintagecomment;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public class VintageCommentRequest {

    // 빈티지 매장 댓글 등록 (vintageId는 경로 변수에서 받는다)
    @Schema(name = "VintageCommentCreate")
    public record Create(
            @Schema(description = "상위 댓글 ID (0이면 최상위 댓글)", example = "0")
            Long parentCommentId,

            @Schema(description = "댓글 내용", example = "이 매장 분위기 정말 좋아요!")
            @NotBlank(message = "댓글을 입력해주세요.")
            String comment
    ) {}

    // 빈티지 매장 댓글 수정 (commentId는 경로 변수에서 받는다)
    @Schema(name = "VintageCommentUpdate")
    public record Update(
            @Schema(description = "수정할 댓글 내용", example = "가격대비 만족도가 높아요!")
            @NotBlank(message = "수정할 내용을 입력해주세요.")
            String comment
    ) {}
}
