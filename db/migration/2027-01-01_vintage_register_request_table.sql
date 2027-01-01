-- ============================================================================
-- NewVintly: 빈티지 매장 등록 요청 테이블(vintage_register_request) 생성
-- 작성일: 2027-01-01
-- 적용 대상: DEV(vintly-dev-mariadb) 및 PRD(vintly-prd-mariadb)
-- 주의:
--   1. PRD는 jpa.hibernate.ddl-auto=validate 이므로 PRD 배포 전 반드시 선적용한다.
--   2. Hibernate ddl-auto=update가 status 컬럼에 CHECK 제약을 붙이는 것을 피하기 위해
--      마이그레이션으로 VARCHAR(20) 테이블을 먼저 생성한다.
-- ============================================================================

CREATE TABLE IF NOT EXISTS vintage_register_request (
    request_id        BIGINT       NOT NULL AUTO_INCREMENT COMMENT '매장 등록 요청 ID',
    requester_id      BIGINT       NOT NULL COMMENT '신청 회원 ID (논리 참조, 탈퇴 시 orphan)',
    shop_name         VARCHAR(100) NOT NULL COMMENT '요청 매장명',
    address           VARCHAR(255) NOT NULL COMMENT '매장 주소',
    instagram         VARCHAR(255) NULL     COMMENT '인스타그램 계정 또는 URL (선택)',
    owner_name        VARCHAR(50)  NOT NULL COMMENT '대표님 이름',
    contact           VARCHAR(30)  NOT NULL COMMENT '연락처',
    privacy_agreed    TINYINT(1)   NOT NULL COMMENT '개인정보 수집·이용 동의 여부',
    privacy_agreed_at DATETIME(6)  NOT NULL COMMENT '개인정보 수집·이용 동의 일시',
    status            VARCHAR(20)  NOT NULL COMMENT '처리 상태 (PENDING, APPROVED, REJECTED)',
    admin_memo        VARCHAR(500) NULL     COMMENT '관리자 검토 메모',
    created_at        DATETIME(6)  NOT NULL COMMENT '생성일시',
    updated_at        DATETIME(6)  NOT NULL COMMENT '수정일시',
    PRIMARY KEY (request_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 적용 확인
SHOW COLUMNS FROM vintage_register_request;
