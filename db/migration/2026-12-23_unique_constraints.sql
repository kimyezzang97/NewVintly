-- ============================================================================
-- NewVintly Batch 3: 무결성 유니크 제약 추가 (member, board_like, vintage_like)
-- 작성일: 2026-12-23
-- 적용 대상: DEV(vintly-dev-mariadb) 및 PRD(vintly-prd-mariadb)
-- 주의: PRD는 jpa.hibernate.ddl-auto=validate 이므로 PRD 배포 전 반드시 선적용한다.
-- ============================================================================

-- [1단계] 사전 중복 데이터 점검 (모든 쿼리 결과가 0행이어야 2단계 DDL이 성공한다)
SELECT email, COUNT(*) AS cnt
FROM member
GROUP BY email
HAVING COUNT(*) > 1;

SELECT nickname, COUNT(*) AS cnt
FROM member
GROUP BY nickname
HAVING COUNT(*) > 1;

SELECT board_id, member_id, COUNT(*) AS cnt
FROM board_like
GROUP BY board_id, member_id
HAVING COUNT(*) > 1;

SELECT vintage_id, member_id, COUNT(*) AS cnt
FROM vintage_like
GROUP BY vintage_id, member_id
HAVING COUNT(*) > 1;

-- [2단계] 기존 중복 좋아요 정리 (만약 1단계에서 board_like/vintage_like 중복이 발견된 경우에만 실행)
-- DELETE bl1 FROM board_like bl1
-- INNER JOIN board_like bl2
--   ON bl1.board_id = bl2.board_id
--  AND bl1.member_id = bl2.member_id
--  AND bl1.board_like_id > bl2.board_like_id;
--
-- DELETE vl1 FROM vintage_like vl1
-- INNER JOIN vintage_like vl2
--   ON vl1.vintage_id = vl2.vintage_id
--  AND vl1.member_id = vl2.member_id
--  AND vl1.vintage_like_id > vl2.vintage_like_id;

-- [3단계] 유니크 제약 추가 (엔티티 @UniqueConstraint 이름과 100% 일치)
ALTER TABLE member
    ADD CONSTRAINT uk_member_email UNIQUE (email),
    ADD CONSTRAINT uk_member_nickname UNIQUE (nickname);

ALTER TABLE board_like
    ADD CONSTRAINT uk_board_like_board_member UNIQUE (board_id, member_id);

ALTER TABLE vintage_like
    ADD CONSTRAINT uk_vintage_like_vintage_member UNIQUE (vintage_id, member_id);

-- [4단계] 적용 확인
SHOW INDEX FROM member WHERE Key_name IN ('uk_member_email', 'uk_member_nickname');
SHOW INDEX FROM board_like WHERE Key_name = 'uk_board_like_board_member';
SHOW INDEX FROM vintage_like WHERE Key_name = 'uk_vintage_like_vintage_member';
