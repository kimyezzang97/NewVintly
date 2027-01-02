package com.vintly.interfaces.admin;

import com.vintly.domain.vintage.entity.Vintage;
import com.vintly.interfaces.vintage.VintageRequest;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Thymeleaf 빈티지 매장 등록·수정 폼 바인딩 객체.
 */
@Getter
@Setter
@NoArgsConstructor
public class AdminVintageForm {

    @NotBlank(message = "매장 이름을 입력해주세요.")
    private String name;

    @NotBlank(message = "시/도 정보를 입력해주세요.")
    private String state;

    @NotBlank(message = "구/시 정보를 입력해주세요.")
    private String district;

    @NotBlank(message = "상세 주소를 입력해주세요.")
    private String detailAddr;

    @NotNull(message = "위도를 입력해주세요.")
    @DecimalMin(value = "-90.0", message = "위도는 -90 이상이어야 합니다.")
    @DecimalMax(value = "90.0", message = "위도는 90 이하이어야 합니다.")
    private BigDecimal lat;

    @NotNull(message = "경도를 입력해주세요.")
    @DecimalMin(value = "-180.0", message = "경도는 -180 이상이어야 합니다.")
    @DecimalMax(value = "180.0", message = "경도는 180 이하이어야 합니다.")
    private BigDecimal lon;

    @Size(max = 255, message = "인스타그램 정보는 255자 이하로 입력해주세요.")
    private String instagram;

    @Size(max = 3, message = "장르는 최대 3개까지 선택할 수 있습니다.")
    private List<Long> genreIds = new ArrayList<>();

    private List<Long> remainImgIdList = new ArrayList<>();

    private Long thumbnailImgId;

    private List<MultipartFile> images = new ArrayList<>();

    public static AdminVintageForm from(Vintage vintage, List<Long> existingImgIds) {
        return from(vintage, existingImgIds, List.of());
    }

    public static AdminVintageForm from(Vintage vintage, List<Long> existingImgIds, List<Long> existingGenreIds) {
        AdminVintageForm form = new AdminVintageForm();
        form.setName(vintage.getName());
        form.setState(vintage.getState());
        form.setDistrict(vintage.getDistrict());
        form.setDetailAddr(vintage.getDetailAddr());
        form.setLat(vintage.getLat());
        form.setLon(vintage.getLon());
        form.setInstagram(vintage.getInstagram());
        form.setGenreIds(existingGenreIds != null ? new ArrayList<>(existingGenreIds) : new ArrayList<>());
        form.setRemainImgIdList(new ArrayList<>(existingImgIds));
        form.setThumbnailImgId(vintage.getVintageImageId());
        return form;
    }

    public List<MultipartFile> nonEmptyImages() {
        if (images == null) {
            return List.of();
        }
        return images.stream()
                .filter(file -> file != null && !file.isEmpty())
                .toList();
    }

    public VintageRequest.CreateVintage toCreateRequest() {
        return new VintageRequest.CreateVintage(
                name, state, district, detailAddr, lat, lon, nonEmptyImages(), instagram,
                genreIds != null ? genreIds : List.of()
        );
    }

    public VintageRequest.UpdateVintage toUpdateRequest() {
        List<Long> remainIds = remainImgIdList != null ? remainImgIdList : List.of();
        List<MultipartFile> newFiles = nonEmptyImages();
        return new VintageRequest.UpdateVintage(
                name, state, district, detailAddr, lat, lon, remainIds, newFiles.isEmpty() ? null : newFiles,
                thumbnailImgId, instagram, genreIds != null ? genreIds : List.of()
        );
    }
}
