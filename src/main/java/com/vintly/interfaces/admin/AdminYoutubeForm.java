package com.vintly.interfaces.admin;

import com.vintly.domain.youtube.entity.YoutubeLink;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class AdminYoutubeForm {

    @NotBlank(message = "유튜브 URL을 입력해 주세요.")
    @Size(max = 500, message = "URL은 500자 이하로 입력해 주세요.")
    @Pattern(regexp = "^https?://.+", message = "http:// 또는 https://로 시작하는 올바른 URL을 입력해 주세요.")
    private String url;

    @NotBlank(message = "제목을 입력해 주세요.")
    @Size(max = 255, message = "제목은 255자 이하로 입력해 주세요.")
    private String title;

    @Size(max = 5000, message = "설명은 5000자 이하로 입력해 주세요.")
    private String description;

    private boolean ad;

    public static AdminYoutubeForm from(YoutubeLink link) {
        AdminYoutubeForm form = new AdminYoutubeForm();
        form.setUrl(link.getUrl());
        form.setTitle(link.getTitle());
        form.setDescription(link.getDescription());
        form.setAd(link.isAd());
        return form;
    }

    public String trimmedUrl() {
        return url != null ? url.trim() : "";
    }

    public String trimmedTitle() {
        return title != null ? title.trim() : "";
    }

    public String normalizedDescription() {
        if (description == null || description.isBlank()) {
            return null;
        }
        return description.trim();
    }
}
