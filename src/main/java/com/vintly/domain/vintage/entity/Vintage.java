package com.vintly.domain.vintage.entity;

import com.vintly.domain.BaseEntity;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Comment;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@AllArgsConstructor
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@EntityListeners(AuditingEntityListener.class) // JPA 생성 시간 자동 적용
@Entity(name = "vintage")
public class Vintage extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "vintage_id")
    private Long vintageId;

    @Comment("빈티지 매장 이름")
    @Column(nullable = false)
    private String name;

    @Comment("큰주소 ex) 경기도, 서울시")
    @Column(nullable = false)
    private String state;

    @Comment("중간주소 ex) 군포시, 강동구(서울 경우)")
    @Column(nullable = false)
    private String district;

    @Comment("상세주소 ex) 아차산로 302")
    @Column(nullable = false, name = "detail_addr")
    private String detailAddr;

    @Comment("위도 ex) 37.566535")
    @Column(nullable = false, precision = 9, scale = 6) // precision : 전체 자리수, scale : 소수점 이하 자리수
    private BigDecimal lat;

    @Comment("경도 ex) 126.977969")
    @Column(nullable = false, precision = 9, scale = 6)
    private BigDecimal  lon;

    @Comment("대표 이미지 ID (FK)")
    @Column(name = "vintage_imgae_id")
    private Long vintageImageId;

    @Comment("인스타그램 계정 또는 URL (선택)")
    @Column(name = "instagram", length = 255)
    private String instagram;

    // 생성자 대신 정적 팩토리 메서드
    public static Vintage create(String name, String state, String district, String detailAddr,
                                 BigDecimal lat, BigDecimal lon, Long vintageImageId) {
        return create(name, state, district, detailAddr, lat, lon, vintageImageId, null);
    }

    public static Vintage create(String name, String state, String district, String detailAddr,
                                 BigDecimal lat, BigDecimal lon, Long vintageImageId, String instagram) {
        Vintage vintage = new Vintage();
        vintage.name = name;
        vintage.state = state;
        vintage.district = district;
        vintage.detailAddr = detailAddr;
        vintage.lat = lat;
        vintage.lon = lon;
        vintage.vintageImageId = vintageImageId;
        vintage.instagram = normalizeInstagram(instagram);
        return vintage;
    }

    public static String normalizeInstagram(String instagram) {
        if (instagram == null) {
            return null;
        }
        String trimmed = instagram.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    // 대표 이미지 적용
    public void updateThumbnail(Long newThumbnailId) {
        if (newThumbnailId == null) {
            throw new IllegalArgumentException("대표 이미지 ID는 null일 수 없습니다.");
        }
        this.vintageImageId = newThumbnailId;
    }

    // 대표 이미지 해제 (모든 이미지 삭제 시)
    public void clearThumbnail() {
        this.vintageImageId = null;
    }

    // 매장 정보 수정 (부분 PATCH 요청에서 누락된 null 필드는 기존 값을 유지한다)
    public void updateInfo(String name, String state, String district, String detailAddr,
                           BigDecimal lat, BigDecimal lon) {
        updateInfo(name, state, district, detailAddr, lat, lon, null);
    }

    // 매장 정보 수정 (instagram은 null이면 기존 값 유지, 빈 문자열이면 미등록(null)으로 초기화)
    public void updateInfo(String name, String state, String district, String detailAddr,
                           BigDecimal lat, BigDecimal lon, String instagram) {
        if (name != null) {
            this.name = name;
        }
        if (state != null) {
            this.state = state;
        }
        if (district != null) {
            this.district = district;
        }
        if (detailAddr != null) {
            this.detailAddr = detailAddr;
        }
        if (lat != null) {
            this.lat = lat;
        }
        if (lon != null) {
            this.lon = lon;
        }
        if (instagram != null) {
            this.instagram = normalizeInstagram(instagram);
        }
    }
}
