package com.vintly.domain.vintagerequest.entity;

import com.vintly.domain.BaseEntity;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Comment;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@EntityListeners(AuditingEntityListener.class)
@Entity(name = "vintageRegisterRequestImg")
@Table(name = "vintage_register_request_img")
public class VintageRegisterRequestImg extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "request_img_id")
    private Long requestImgId;

    @Comment("매장 등록 요청 ID (논리 참조)")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "request_id", nullable = false, foreignKey = @ForeignKey(ConstraintMode.NO_CONSTRAINT))
    private VintageRegisterRequest request;

    @Comment("이미지 URL")
    @Column(name = "img_path", nullable = false, length = 500)
    private String imgPath;

    @Comment("정렬 순서 (0부터 시작)")
    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    public static VintageRegisterRequestImg create(VintageRegisterRequest request, String imgPath, int sortOrder) {
        VintageRegisterRequestImg img = new VintageRegisterRequestImg();
        img.request = request;
        img.imgPath = imgPath;
        img.sortOrder = sortOrder;
        return img;
    }
}
