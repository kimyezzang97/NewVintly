-- ============================================================================
-- NewVintly: 빈티지 매장 등록 요청 사진 컬럼 및 이미지 테이블 추가
-- 작성일: 2027-01-01
-- 적용 대상: DEV(vintly-dev-mariadb) 및 PRD(vintly-prd-mariadb)
-- 주의: PRD는 jpa.hibernate.ddl-auto=validate 이므로 PRD 배포 전 반드시 선적용한다.
-- ============================================================================

-- [1단계] 대표 소유 확인 사진 경로 컬럼 추가 (선택)
ALTER TABLE vintage_register_request
    ADD COLUMN IF NOT EXISTS ownership_proof_img_path VARCHAR(500) NULL COMMENT '대표 소유 확인 사진 경로 (선택)';

-- [2단계] 매장 등록 요청 첨부 사진 테이블 생성 (최대 10장, 물리 FK 없음)
CREATE TABLE IF NOT EXISTS vintage_register_request_img (
    request_img_id BIGINT       NOT NULL AUTO_INCREMENT COMMENT '매장 등록 요청 이미지 ID',
    request_id     BIGINT       NOT NULL COMMENT '매장 등록 요청 ID (논리 참조)',
    img_path       VARCHAR(500) NOT NULL COMMENT '이미지 URL',
    sort_order     INT          NOT NULL COMMENT '정렬 순서 (0부터 시작)',
    created_at     DATETIME(6)  NOT NULL COMMENT '생성일시',
    updated_at     DATETIME(6)  NOT NULL COMMENT '수정일시',
    PRIMARY KEY (request_img_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- [3단계] 적용 확인
SHOW COLUMNS FROM vintage_register_request LIKE 'ownership_proof_img_path';
SHOW COLUMNS FROM vintage_register_request_img;
