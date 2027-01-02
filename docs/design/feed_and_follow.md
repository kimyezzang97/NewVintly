# SNS 피드(Feed) · 팔로우(Follow) · 유저 프로필 설계

> 최종 업데이트: 2027-01-02

## 1. 목적 및 개요
- 빈티지 코디·방문 인증·득템 사진을 공유하고 회원 간 서로 팔로우할 수 있는 인스타그램 스타일의 SNS 피드 메뉴(`/feed`)와 유저 프로필(`/users/{memberId}`), 닉네임 유저 검색 기능을 제공한다.
- 피드 작성 시 **방문 빈티지 매장 태그(선택 0~1곳)**와 **장르 태그(선택 0~3개)**를 연결해 빈티지 플랫폼 고유의 탐색 경험을 강화한다.

## 2. 데이터 모델 (물리 FK 없음)
SQL 마이그레이션: [`db/migration/2027-01-02_feed_and_follow_tables.sql`](../../db/migration/2027-01-02_feed_and_follow_tables.sql)

- `member.bio` (`VARCHAR(150) NULL`): 한 줄 소개
- `member_follow`: 단방향 팔로우 (`UNIQUE(follower_id, following_id)`)
- `feed`: 피드 본문 (`content` 최대 1000자, 선택 `vintage_id`)
- `feed_img`: 피드 사진 (필수 1~5장)
- `feed_genre`: 피드-장르 매핑 (선택 최대 3개, `UNIQUE(feed_id, genre_id)`)
- `feed_like`: 좋아요 (`UNIQUE(feed_id, member_id)`)
- `feed_comment`: 댓글/대댓글 (`parent_comment_id`, 최대 500자)

## 3. 보안 · 차단 · 탈퇴 연동
- **차단 연동 (`MemberBlockService.block`):** 회원 차단 시 양방향 팔로우 관계를 자동 해제하며, 차단 관계에서는 팔로우 불가 및 피드/유저 검색/댓글에서 상호 차단 규칙 적용.
- **회원 탈퇴 (`MemberService.withdrawMember`):** 팔로우 관계 및 피드 좋아요 삭제, 작성 피드·댓글 작성자명 익명화(`del_{memberId}`).
- **신고 연동:** `ReportTargetType`에 `FEED`, `FEED_COMMENT` 추가하여 기존 신고 및 `/admin/reports` 처리 흐름과 통합.
- **관리자 화면:** `/admin/feeds` 및 `/admin/feeds/{id}`에서 피드/댓글 열람 및 삭제 지원.

## 4. API 명세
- `PATCH /api/v1/members/me/bio` (인증 필수): 한 줄 소개 수정/삭제
- `GET /api/v1/users/search?keyword=` (공개), `GET /api/v1/users/{memberId}` (공개), `GET /api/v1/users/{memberId}/feeds` (공개), `GET /api/v1/users/{memberId}/followers|following` (공개)
- `POST|DELETE /api/v1/users/{memberId}/follow` (인증 필수)
- `GET /api/v1/feeds` (공개, 커서 페이징 + `genreId`/`vintageId` 필터), `GET /api/v1/feeds/following` (인증 필수), `GET /api/v1/feeds/{feedId}` (공개)
- `POST|PUT|DELETE /api/v1/feeds`, `POST|DELETE /api/v1/feeds/{feedId}/likes`, `POST|PUT|DELETE /api/v1/feeds/{feedId}/comments` (인증 필수)
