# 1:1 요청 · 문의하기 (Inquiry) 설계

> 최종 업데이트: 2027-01-01

## 1. 목적 및 개요
- 로그인한 회원이 기능 제안, 매장 정보 수정 제보, 오류/버그 제보, 이용 문의 등을 남기고, 마이페이지에서 처리 상태와 관리자 답변을 확인할 수 있는 1:1 문의 기능이다.
- 관리자는 `/admin/inquiries`에서 접수된 문의를 상태·유형·키워드별로 필터링하여 확인하고, `확인 중` 전환 또는 `답변 등록/수정`(자동 `답변 완료` 전환)을 수행한다.

## 2. 데이터 모델 (물리 FK 없음)
SQL 마이그레이션: [`db/migration/2027-01-01_inquiry_tables.sql`](../../db/migration/2027-01-01_inquiry_tables.sql)

| 테이블 | 주요 컬럼 | 비고 |
| --- | --- | --- |
| `inquiry` | `inquiry_id`, `member_id`, `category`, `title`, `content`, `status`, `admin_reply`, `answered_at` | `ConstraintMode.NO_CONSTRAINT`, 회원 탈퇴 시 이력 보존 |
| `inquiry_img` | `inquiry_img_id`, `inquiry_id`, `img_path`, `sort_order` | 선택 첨부, 최대 3장 |

### 유형 (`InquiryCategory`) & 상태 (`InquiryStatus`)
- 유형: `FEATURE_REQUEST` (기능 제안 / 요청), `SHOP_INFO` (매장 정보 수정), `BUG_REPORT` (오류 / 버그 제보), `GENERAL` (서비스 이용 문의), `OTHER` (기타 문의)
- 상태: `PENDING` (접수됨) → `IN_PROGRESS` (확인 중) → `ANSWERED` (답변 완료)

## 3. API 명세 (로그인 필수)
- `POST /api/v1/inquiries` (`multipart/form-data`): `category`, `title` (최대 100자), `content` (최대 2000자), `images` (선택, 최대 3장) → `{ inquiryId }`
- `GET /api/v1/inquiries/me`: 본인이 작성한 문의 목록을 최신순으로 조회 (첨부 이미지 및 관리자 답변 포함, IN 절 배치 조회로 N+1 방지).

## 4. 관리자 화면
- `/admin/inquiries`: 상태별 카운트 탭, 유형 필터, 키워드 검색, 페이징.
- `/admin/inquiries/{id}`: 문의 본문·작성자·첨부 이미지 확인, `확인 중으로 변경`, `답변 등록/수정` (CSRF 보호).
- `/admin` 대시보드 빠른 작업에 `미답변 문의 · 요청` 건수(`PENDING + IN_PROGRESS`) 노출.
