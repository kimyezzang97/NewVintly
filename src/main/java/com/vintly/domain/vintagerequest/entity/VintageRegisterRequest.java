package com.vintly.domain.vintagerequest.entity;

import com.vintly.domain.BaseEntity;
import com.vintly.domain.member.entity.Member;
import com.vintly.domain.vintage.entity.Vintage;
import com.vintly.domain.vintagerequest.VintageRegisterRequestStatus;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Comment;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@EntityListeners(AuditingEntityListener.class)
@Entity(name = "vintageRegisterRequest")
@Table(name = "vintage_register_request")
public class VintageRegisterRequest extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "request_id")
    private Long requestId;

    @Comment("신청 회원 ID (탈퇴 시 orphan, 요청 이력은 보존한다)")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "requester_id", nullable = false, foreignKey = @ForeignKey(ConstraintMode.NO_CONSTRAINT))
    private Member requester;

    @Comment("요청 매장명")
    @Column(name = "shop_name", nullable = false, length = 100)
    private String shopName;

    @Comment("매장 주소")
    @Column(name = "address", nullable = false, length = 255)
    private String address;

    @Comment("인스타그램 계정 또는 URL (선택)")
    @Column(name = "instagram", length = 255)
    private String instagram;

    @Comment("대표님 이름")
    @Column(name = "owner_name", nullable = false, length = 50)
    private String ownerName;

    @Comment("연락처")
    @Column(name = "contact", nullable = false, length = 30)
    private String contact;

    @Comment("개인정보 수집·이용 동의 여부")
    @Column(name = "privacy_agreed", nullable = false)
    private boolean privacyAgreed;

    @Comment("개인정보 수집·이용 동의 일시")
    @Column(name = "privacy_agreed_at", nullable = false)
    private LocalDateTime privacyAgreedAt;

    @Comment("처리 상태")
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "status", nullable = false, length = 20)
    private VintageRegisterRequestStatus status;

    @Comment("관리자 검토 메모 (선택)")
    @Column(name = "admin_memo", length = 500)
    private String adminMemo;

    @Comment("대표 소유 확인 사진 경로 (선택)")
    @Column(name = "ownership_proof_img_path", length = 500)
    private String ownershipProofImgPath;

    public static VintageRegisterRequest create(
            Member requester,
            String shopName,
            String address,
            String instagram,
            String ownerName,
            String contact,
            boolean privacyAgreed
    ) {
        return create(requester, shopName, address, instagram, ownerName, contact, privacyAgreed, null);
    }

    public static VintageRegisterRequest create(
            Member requester,
            String shopName,
            String address,
            String instagram,
            String ownerName,
            String contact,
            boolean privacyAgreed,
            String ownershipProofImgPath
    ) {
        if (requester == null) {
            throw new IllegalArgumentException("신청 회원 정보가 필요합니다.");
        }
        if (!privacyAgreed) {
            throw new IllegalArgumentException("개인정보 수집·이용 동의가 필요합니다.");
        }

        VintageRegisterRequest request = new VintageRegisterRequest();
        request.requester = requester;
        request.shopName = requireTrimmed(shopName, "매장명을 입력해주세요.");
        request.address = requireTrimmed(address, "주소를 입력해주세요.");
        request.instagram = Vintage.normalizeInstagram(instagram);
        request.ownerName = requireTrimmed(ownerName, "대표님 이름을 입력해주세요.");
        request.contact = requireTrimmed(contact, "연락처를 입력해주세요.");
        request.privacyAgreed = true;
        request.privacyAgreedAt = LocalDateTime.now();
        request.status = VintageRegisterRequestStatus.PENDING;
        request.ownershipProofImgPath = normalizeOptionalMemo(ownershipProofImgPath);
        return request;
    }

    /** 관리자 승인 (PENDING → APPROVED). 이미 처리된 요청은 재처리할 수 없다. */
    public void approve(String memo) {
        ensurePending();
        this.status = VintageRegisterRequestStatus.APPROVED;
        this.adminMemo = normalizeOptionalMemo(memo);
    }

    /** 관리자 반려 (PENDING → REJECTED). 이미 처리된 요청은 재처리할 수 없다. */
    public void reject(String memo) {
        ensurePending();
        this.status = VintageRegisterRequestStatus.REJECTED;
        this.adminMemo = normalizeOptionalMemo(memo);
    }

    private void ensurePending() {
        if (this.status != VintageRegisterRequestStatus.PENDING) {
            throw new IllegalStateException("이미 처리된 매장 등록 요청입니다. (현재 상태: " + this.status.getDescription() + ")");
        }
    }

    private static String requireTrimmed(String value, String message) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException(message);
        }
        return value.trim();
    }

    private static String normalizeOptionalMemo(String memo) {
        if (memo == null) {
            return null;
        }
        String trimmed = memo.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
