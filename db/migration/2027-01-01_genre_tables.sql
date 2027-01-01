-- ============================================================================
-- NewVintly: 빈티지 샵 장르 마스터 및 매핑 테이블 생성 (초기 17개 장르 시드 포함)
-- 작성일: 2027-01-01
-- 적용 대상: DEV(vintly-dev-mariadb) 및 PRD(vintly-prd-mariadb)
-- 주의: PRD는 jpa.hibernate.ddl-auto=validate 이므로 PRD 배포 전 반드시 선적용한다.
-- ============================================================================

-- [1단계] 장르 마스터 테이블
CREATE TABLE IF NOT EXISTS genre (
    genre_id   BIGINT      NOT NULL AUTO_INCREMENT COMMENT '장르 ID',
    name       VARCHAR(30) NOT NULL COMMENT '장르명',
    sort_order INT         NOT NULL DEFAULT 0 COMMENT '노출 순서',
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '생성일시',
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '수정일시',
    PRIMARY KEY (genre_id),
    CONSTRAINT uk_genre_name UNIQUE (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- [2단계] 빈티지 매장 ↔ 장르 매핑 테이블 (물리 FK 없음)
CREATE TABLE IF NOT EXISTS vintage_genre (
    vintage_genre_id BIGINT      NOT NULL AUTO_INCREMENT COMMENT '매장-장르 매핑 ID',
    vintage_id       BIGINT      NOT NULL COMMENT '빈티지 매장 ID (논리 참조)',
    genre_id         BIGINT      NOT NULL COMMENT '장르 ID (논리 참조)',
    created_at       DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '생성일시',
    updated_at       DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '수정일시',
    PRIMARY KEY (vintage_genre_id),
    CONSTRAINT uk_vintage_genre UNIQUE (vintage_id, genre_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- [3단계] 매장 등록 요청 ↔ 장르 매핑 테이블 (물리 FK 없음)
CREATE TABLE IF NOT EXISTS vintage_register_request_genre (
    request_genre_id BIGINT      NOT NULL AUTO_INCREMENT COMMENT '요청-장르 매핑 ID',
    request_id       BIGINT      NOT NULL COMMENT '매장 등록 요청 ID (논리 참조)',
    genre_id         BIGINT      NOT NULL COMMENT '장르 ID (논리 참조)',
    created_at       DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '생성일시',
    updated_at       DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '수정일시',
    PRIMARY KEY (request_genre_id),
    CONSTRAINT uk_vintage_register_request_genre UNIQUE (request_id, genre_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- [4단계] 초기 17개 장르 시드 (중복 시 무시)
INSERT IGNORE INTO genre (name, sort_order, created_at, updated_at) VALUES
    ('아메카지', 1, NOW(6), NOW(6)),
    ('워크웨어', 2, NOW(6), NOW(6)),
    ('밀리터리', 3, NOW(6), NOW(6)),
    ('아웃도어', 4, NOW(6), NOW(6)),
    ('스트리트', 5, NOW(6), NOW(6)),
    ('디자이너', 6, NOW(6), NOW(6)),
    ('아메리카', 7, NOW(6), NOW(6)),
    ('유럽', 8, NOW(6), NOW(6)),
    ('일본', 9, NOW(6), NOW(6)),
    ('러블리', 10, NOW(6), NOW(6)),
    ('보헤미안', 11, NOW(6), NOW(6)),
    ('서브컬처', 12, NOW(6), NOW(6)),
    ('레트로', 13, NOW(6), NOW(6)),
    ('스포츠', 14, NOW(6), NOW(6)),
    ('바이커', 15, NOW(6), NOW(6)),
    ('리메이크', 16, NOW(6), NOW(6)),
    ('잡화', 17, NOW(6), NOW(6));

-- [5단계] 적용 확인
SELECT genre_id, name, sort_order FROM genre ORDER BY sort_order ASC, genre_id ASC;
