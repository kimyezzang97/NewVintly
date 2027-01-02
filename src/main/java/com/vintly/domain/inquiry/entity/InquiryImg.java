package com.vintly.domain.inquiry.entity;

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
@Entity(name = "inquiryImg")
@Table(name = "inquiry_img")
public class InquiryImg extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "inquiry_img_id")
    private Long inquiryImgId;

    @Comment("문의 ID (물리 FK 없음)")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "inquiry_id", nullable = false, foreignKey = @ForeignKey(ConstraintMode.NO_CONSTRAINT))
    private Inquiry inquiry;

    @Comment("첨부 이미지 URL")
    @Column(name = "img_path", nullable = false, length = 500)
    private String imgPath;

    @Comment("이미지 정렬 순서")
    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    public static InquiryImg create(Inquiry inquiry, String imgPath, int sortOrder) {
        if (inquiry == null) {
            throw new IllegalArgumentException("문의 정보가 필요합니다.");
        }
        if (imgPath == null || imgPath.isBlank()) {
            throw new IllegalArgumentException("이미지 경로가 필요합니다.");
        }
        InquiryImg img = new InquiryImg();
        img.inquiry = inquiry;
        img.imgPath = imgPath.trim();
        img.sortOrder = Math.max(0, sortOrder);
        return img;
    }
}
