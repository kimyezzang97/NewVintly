-- ============================================================================
-- NewVintly: 1:1 요청 · 문의하기 (inquiry / inquiry_img) 테이블 생성
-- 작성일: 2027-01-01
-- 적용 대상: DEV(vintly-dev-mariadb) 및 PRD(vintly-prd-mariadb)
-- 주의: PRD는 jpa.hibernate.ddl-auto=validate 이므로 PRD 배포 전 반드시 선적용한다.
-- ============================================================================

-- [1단계] 문의/요청 본문 테이블 (물리 FK 없음)
CREATE TABLE IF NOT EXISTS inquiry (
    inquiry_id  BIGINT        NOT NULL AUTO_INCREMENT COMMENT '문의 ID',
    member_id   BIGINT        NOT NULL COMMENT '작성 회원 ID (논리 참조, 탈퇴 시 이력 보존)',
    category    VARCHAR(30)   NOT NULL COMMENT '문의 유형 (FEATURE_REQUEST/SHOP_INFO/BUG_REPORT/GENERAL/OTHER)',
    title       VARCHAR(100)  NOT NULL COMMENT '문의 제목',
    content     VARCHAR(2000) NOT NULL COMMENT '문의 내용',
    status      VARCHAR(20)   NOT NULL DEFAULT 'PENDING' COMMENT '처리 상태 (PENDING/IN_PROGRESS/ANSWERED)',
    admin_reply VARCHAR(2000) NULL COMMENT '관리자 답변 내용',
    answered_at DATETIME(6)   NULL COMMENT '답변 등록/수정 일시',
    created_at  DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '생성일시',
    updated_at  DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '수정일시',
    PRIMARY KEY (inquiry_id),
    INDEX idx_inquiry_member_id (member_id),
    INDEX idx_inquiry_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- [2단계] 문의 첨부 이미지 테이블 (선택, 최대 3장, 물리 FK 없음)
CREATE TABLE IF NOT EXISTS inquiry_img (
    inquiry_img_id BIGINT       NOT NULL AUTO_INCREMENT COMMENT '문의 이미지 ID',
    inquiry_id     BIGINT       NOT NULL COMMENT '문의 ID (논리 참조)',
    img_path       VARCHAR(500) NOT NULL COMMENT '이미지 URL',
    sort_order     INT          NOT NULL DEFAULT 0 COMMENT '정렬 순서',
    created_at     DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '생성일시',
    updated_at     DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '수정일시',
    PRIMARY KEY (inquiry_img_id),
    INDEX idx_inquiry_img_inquiry_id (inquiry_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- [3단계] 적용 확인
SHOW TABLES LIKE 'inquiry%';
