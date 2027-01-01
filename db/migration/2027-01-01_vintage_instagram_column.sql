-- ============================================================================
-- NewVintly: 빈티지 매장(vintage) 인스타그램 컬럼 추가
-- 작성일: 2027-01-01
-- 적용 대상: DEV(vintly-dev-mariadb) 및 PRD(vintly-prd-mariadb)
-- 주의: PRD는 jpa.hibernate.ddl-auto=validate 이므로 PRD 배포 전 반드시 선적용한다.
-- ============================================================================

-- [1단계] nullable 컬럼 추가 (기존 매장 데이터는 NULL 유지)
ALTER TABLE vintage
    ADD COLUMN IF NOT EXISTS instagram VARCHAR(255) NULL COMMENT '인스타그램 계정 또는 URL (선택)';

-- [2단계] 적용 확인
SHOW COLUMNS FROM vintage LIKE 'instagram';
