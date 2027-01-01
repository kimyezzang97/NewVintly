package com.vintly.domain.inquiry.entity;

import com.vintly.domain.BaseEntity;
import com.vintly.domain.inquiry.InquiryCategory;
import com.vintly.domain.inquiry.InquiryStatus;
import com.vintly.domain.member.entity.Member;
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
@Entity(name = "inquiry")
@Table(name = "inquiry")
public class Inquiry extends BaseEntity {

    public static final int MAX_TITLE_LENGTH = 100;
    public static final int MAX_CONTENT_LENGTH = 2000;
    public static final int MAX_REPLY_LENGTH = 2000;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "inquiry_id")
    private Long inquiryId;

    @Comment("작성 회원 ID (탈퇴 시 orphan, 문의 이력은 보존한다)")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_id", nullable = false, foreignKey = @ForeignKey(ConstraintMode.NO_CONSTRAINT))
    private Member member;

    @Comment("문의 유형")
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "category", nullable = false, length = 30)
    private InquiryCategory category;

    @Comment("문의 제목")
    @Column(name = "title", nullable = false, length = MAX_TITLE_LENGTH)
    private String title;

    @Comment("문의 내용")
    @Column(name = "content", nullable = false, length = MAX_CONTENT_LENGTH)
    private String content;

    @Comment("처리 상태")
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "status", nullable = false, length = 20)
    private InquiryStatus status;

    @Comment("관리자 답변 내용")
    @Column(name = "admin_reply", length = MAX_REPLY_LENGTH)
    private String adminReply;

    @Comment("답변 등록/수정 일시")
    @Column(name = "answered_at")
    private LocalDateTime answeredAt;

    public static Inquiry create(
            Member member,
            InquiryCategory category,
            String title,
            String content
    ) {
        if (member == null) {
            throw new IllegalArgumentException("작성 회원 정보가 필요합니다.");
        }
        if (category == null) {
            throw new IllegalArgumentException("문의 유형을 선택해주세요.");
        }
        String normalizedTitle = requireTrimmed(title, MAX_TITLE_LENGTH, "제목을 입력해주세요.", "제목은 " + MAX_TITLE_LENGTH + "자 이하로 입력해주세요.");
        String normalizedContent = requireTrimmed(content, MAX_CONTENT_LENGTH, "문의 내용을 입력해주세요.", "문의 내용은 " + MAX_CONTENT_LENGTH + "자 이하로 입력해주세요.");

        Inquiry inquiry = new Inquiry();
        inquiry.member = member;
        inquiry.category = category;
        inquiry.title = normalizedTitle;
        inquiry.content = normalizedContent;
        inquiry.status = InquiryStatus.PENDING;
        return inquiry;
    }

    /** 관리자 확인 중 상태 전환 (PENDING -> IN_PROGRESS). */
    public void markInProgress() {
        if (this.status == InquiryStatus.ANSWERED) {
            throw new IllegalStateException("이미 답변 완료된 문의는 확인 중 상태로 변경할 수 없습니다.");
        }
        this.status = InquiryStatus.IN_PROGRESS;
    }

    /** 관리자 답변 등록 및 수정 (자동 ANSWERED 전환). */
    public void answer(String reply) {
        this.adminReply = requireTrimmed(reply, MAX_REPLY_LENGTH, "답변 내용을 입력해주세요.", "답변은 " + MAX_REPLY_LENGTH + "자 이하로 입력해주세요.");
        this.status = InquiryStatus.ANSWERED;
        this.answeredAt = LocalDateTime.now();
    }

    private static String requireTrimmed(String value, int maxLength, String emptyMessage, String maxMessage) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException(emptyMessage);
        }
        String trimmed = value.trim();
        if (trimmed.length() > maxLength) {
            throw new IllegalArgumentException(maxMessage);
        }
        return trimmed;
    }
}
