package com.vintly.interfaces.feed;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public class FeedRequest {

    public record Create(
            @Schema(description = "피드 내용/캡션", example = "성수동에서 득템한 90s 워크자켓 코디")
            @NotBlank(message = "피드 내용을 입력해주세요.")
            @Size(max = 1000, message = "피드 내용은 1000자 이하로 입력해주세요.")
            String content,

            @Schema(description = "피드 사진 (필수, 1~5장)")
            @NotNull(message = "피드 사진은 최소 1장 이상 첨부해주세요.")
            @Size(min = 1, max = 5, message = "피드 사진은 1장 이상 5장 이하만 업로드 가능합니다.")
            List<MultipartFile> images,

            @Schema(description = "방문 빈티지 매장 ID (선택)")
            Long vintageId,

            @Schema(description = "장르 ID 목록 (선택, 최대 3개)")
            @Size(max = 3, message = "장르는 최대 3개까지 선택할 수 있습니다.")
            List<Long> genreIds
    ) {}

    public record Update(
            @Schema(description = "피드 내용/캡션")
            @NotBlank(message = "피드 내용을 입력해주세요.")
            @Size(max = 1000, message = "피드 내용은 1000자 이하로 입력해주세요.")
            String content,

            @Schema(description = "유지할 기존 이미지 ID 목록")
            List<Long> remainImgIdList,

            @Schema(description = "기존 이미지를 모두 삭제하고 새 이미지로 교체할지 여부")
            Boolean clearRemainImages,

            @Schema(description = "추가할 새 이미지 (기존 포함 최대 5장)")
            @Size(max = 5, message = "피드 사진은 최대 5장까지 업로드 가능합니다.")
            List<MultipartFile> images,

            @Schema(description = "방문 빈티지 매장 ID (선택)")
            Long vintageId,

            @Schema(description = "방문 매장 태그 해제 여부")
            Boolean clearVintage,

            @Schema(description = "장르 ID 목록 (선택, 최대 3개)")
            @Size(max = 3, message = "장르는 최대 3개까지 선택할 수 있습니다.")
            List<Long> genreIds,

            @Schema(description = "장르 태그 전체 해제 여부")
            Boolean clearGenres
    ) {}

    public record CreateComment(
            @Schema(description = "부모 댓글 ID (0 또는 미전달 시 최상위 댓글)", example = "0")
            Long parentCommentId,

            @Schema(description = "댓글 내용", example = "자켓 핏 너무 멋지네요!")
            @NotBlank(message = "댓글 내용을 입력해주세요.")
            @Size(max = 500, message = "댓글은 500자 이하로 입력해주세요.")
            String comment
    ) {}

    public record UpdateComment(
            @Schema(description = "수정할 댓글 내용")
            @NotBlank(message = "댓글 내용을 입력해주세요.")
            @Size(max = 500, message = "댓글은 500자 이하로 입력해주세요.")
            String comment
    ) {}
}
