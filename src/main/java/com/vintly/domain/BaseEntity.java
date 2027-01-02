package com.vintly.domain;

import jakarta.persistence.Column;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.MappedSuperclass;
import lombok.Getter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;

@Getter
@MappedSuperclass
@EntityListeners(AuditingEntityListener.class)
public class BaseEntity {

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false) // 2025-07-02 12:45:30
    private LocalDateTime createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false) //2025-07-02 12:45:30
    private LocalDateTime updatedAt;

    /**
     * 연관 이미지/장르 등 하위 테이블만 변경된 경우에도 본문 엔티티의 수정 시각을 갱신한다.
     */
    public void touchUpdatedAt() {
        this.updatedAt = LocalDateTime.now();
    }
}
