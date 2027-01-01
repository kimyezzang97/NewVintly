-- ============================================================================
-- NewVintly: 회원(member) 프로필 이미지 경로 컬럼 추가
-- 작성일: 2027-01-01
-- 적용 대상: DEV(vintly-dev-mariadb) 및 PRD(vintly-prd-mariadb)
-- 주의: PRD는 jpa.hibernate.ddl-auto=validate 이므로 PRD 배포 전 반드시 선적용한다.
-- ============================================================================

ALTER TABLE member
    ADD COLUMN IF NOT EXISTS profile_img_path VARCHAR(500) NULL COMMENT '프로필 이미지 URL (선택)';

SHOW COLUMNS FROM member LIKE 'profile_img_path';
