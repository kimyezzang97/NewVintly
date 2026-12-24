package com.vintly.interfaces.vintagecomment;

import com.vintly.domain.vintagecomment.service.VintageCommentService;
import com.vintly.infra.config.swagger.api.SwaggerVintageCommentApi;
import com.vintly.infra.util.SecurityUtil;
import com.vintly.interfaces.presentation.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/vintages/{vintageId}/comments")
@RequiredArgsConstructor
@Validated
public class VintageCommentController implements SwaggerVintageCommentApi {

    private final VintageCommentService vintageCommentService;

    @PostMapping
    public ApiResponse<VintageCommentResponse.Create> createComment(@PathVariable Long vintageId,
                                                                    @Valid @RequestBody VintageCommentRequest.Create req) {
        Long commentId = vintageCommentService.create(vintageId, SecurityUtil.getCurrentMemberId(), req.parentCommentId(), req.comment());
        Long parentId = req.parentCommentId() != null ? req.parentCommentId() : 0L;
        return new ApiResponse<>(true, 200, "", new VintageCommentResponse.Create(commentId, parentId));
    }

    @PutMapping("/{commentId}")
    public ApiResponse<?> updateComment(@PathVariable Long vintageId,
                                        @PathVariable Long commentId,
                                        @Valid @RequestBody VintageCommentRequest.Update req) {
        vintageCommentService.update(vintageId, commentId, SecurityUtil.getCurrentMemberId(), req.comment());
        return new ApiResponse<>(true, 200, "댓글이 수정되었습니다.", null);
    }

    @DeleteMapping("/{commentId}")
    public ApiResponse<?> deleteComment(@PathVariable Long vintageId,
                                        @PathVariable Long commentId) {
        vintageCommentService.delete(vintageId, commentId, SecurityUtil.getCurrentMemberId());
        return new ApiResponse<>(true, 200, "댓글이 삭제되었습니다.", null);
    }
}
