-- ============================================================================
-- NewVintly: SNS 피드(Feed) · 팔로우(Follow) · 회원 한 줄 소개(bio) 마이그레이션
-- 작성일: 2027-01-02
-- 적용 대상: DEV(vintly-dev-mariadb) 및 PRD(vintly-prd-mariadb)
-- 주의: PRD는 jpa.hibernate.ddl-auto=validate 이므로 PRD 배포 전 반드시 선적용한다.
-- ============================================================================

-- [1단계] member 한 줄 소개(bio) 컬럼 추가
ALTER TABLE member
    ADD COLUMN IF NOT EXISTS bio VARCHAR(150) NULL COMMENT '회원 한 줄 소개 (선택)';

-- [2단계] 팔로우 매핑 테이블 (단방향, 물리 FK 없음)
CREATE TABLE IF NOT EXISTS member_follow (
    follow_id    BIGINT      NOT NULL AUTO_INCREMENT COMMENT '팔로우 ID',
    follower_id  BIGINT      NOT NULL COMMENT '팔로우하는 회원 ID (논리 참조)',
    following_id BIGINT      NOT NULL COMMENT '팔로우 대상 회원 ID (논리 참조)',
    created_at   DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '생성일시',
    updated_at   DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '수정일시',
    PRIMARY KEY (follow_id),
    CONSTRAINT uk_member_follow UNIQUE (follower_id, following_id),
    INDEX idx_member_follow_follower (follower_id),
    INDEX idx_member_follow_following (following_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- [3단계] 피드 본문 테이블 (물리 FK 없음)
CREATE TABLE IF NOT EXISTS feed (
    feed_id         BIGINT        NOT NULL AUTO_INCREMENT COMMENT '피드 ID',
    member_id       BIGINT        NOT NULL COMMENT '작성자 ID (논리 참조, 탈퇴 시 익명화)',
    author_nickname VARCHAR(30)   NOT NULL COMMENT '작성 당시 닉네임',
    content         VARCHAR(1000) NOT NULL COMMENT '피드 캡션/본문',
    vintage_id      BIGINT        NULL COMMENT '방문 빈티지 매장 ID (선택, 논리 참조)',
    created_at      DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '생성일시',
    updated_at      DATETIME(6)   NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '수정일시',
    PRIMARY KEY (feed_id),
    INDEX idx_feed_member_id (member_id),
    INDEX idx_feed_vintage_id (vintage_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- [4단계] 피드 이미지 테이블 (필수 1~5장, 물리 FK 없음)
CREATE TABLE IF NOT EXISTS feed_img (
    feed_img_id BIGINT       NOT NULL AUTO_INCREMENT COMMENT '피드 이미지 ID',
    feed_id     BIGINT       NOT NULL COMMENT '피드 ID (논리 참조)',
    img_path    VARCHAR(500) NOT NULL COMMENT '이미지 URL',
    sort_order  INT          NOT NULL DEFAULT 0 COMMENT '정렬 순서',
    created_at  DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '생성일시',
    updated_at  DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '수정일시',
    PRIMARY KEY (feed_img_id),
    INDEX idx_feed_img_feed_id (feed_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- [5단계] 피드 장르 매핑 테이블 (선택 최대 3개, 물리 FK 없음)
CREATE TABLE IF NOT EXISTS feed_genre (
    feed_genre_id BIGINT      NOT NULL AUTO_INCREMENT COMMENT '피드-장르 매핑 ID',
    feed_id       BIGINT      NOT NULL COMMENT '피드 ID (논리 참조)',
    genre_id      BIGINT      NOT NULL COMMENT '장르 ID (논리 참조)',
    created_at    DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '생성일시',
    updated_at    DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '수정일시',
    PRIMARY KEY (feed_genre_id),
    CONSTRAINT uk_feed_genre UNIQUE (feed_id, genre_id),
    INDEX idx_feed_genre_genre_id (genre_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- [6단계] 피드 좋아요 테이블 (물리 FK 없음)
CREATE TABLE IF NOT EXISTS feed_like (
    feed_like_id BIGINT      NOT NULL AUTO_INCREMENT COMMENT '피드 좋아요 ID',
    feed_id      BIGINT      NOT NULL COMMENT '피드 ID (논리 참조)',
    member_id    BIGINT      NOT NULL COMMENT '회원 ID (논리 참조)',
    created_at   DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '생성일시',
    updated_at   DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '수정일시',
    PRIMARY KEY (feed_like_id),
    CONSTRAINT uk_feed_like UNIQUE (feed_id, member_id),
    INDEX idx_feed_like_member_id (member_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- [7단계] 피드 댓글 테이블 (물리 FK 없음)
CREATE TABLE IF NOT EXISTS feed_comment (
    feed_comment_id   BIGINT       NOT NULL AUTO_INCREMENT COMMENT '피드 댓글 ID',
    feed_id           BIGINT       NOT NULL COMMENT '피드 ID (논리 참조)',
    member_id         BIGINT       NOT NULL COMMENT '작성자 ID (논리 참조, 탈퇴 시 익명화)',
    author_nickname   VARCHAR(30)  NOT NULL COMMENT '작성 당시 닉네임',
    parent_comment_id BIGINT       NOT NULL DEFAULT 0 COMMENT '부모 댓글 ID (0이면 최상위)',
    content           VARCHAR(500) NOT NULL COMMENT '댓글 내용',
    created_at        DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '생성일시',
    updated_at        DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6) COMMENT '수정일시',
    PRIMARY KEY (feed_comment_id),
    INDEX idx_feed_comment_feed_id (feed_id),
    INDEX idx_feed_comment_member_id (member_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- [8단계] 적용 확인
SHOW COLUMNS FROM member LIKE 'bio';
SHOW TABLES LIKE 'member_follow';
SHOW TABLES LIKE 'feed%';
