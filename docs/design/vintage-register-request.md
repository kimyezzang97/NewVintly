# 빈티지 매장 등록 요청 기능

사용자가 신규 빈티지 매장 등록을 요청하면 DB에 저장하고, 관리자가 어드민(`/admin/vintage-requests`)에서 내용을 확인·승인/반려한 뒤 실제 매장으로 등록할 수 있게 한다.

---

## 1. 배포 전 반드시 할 것

**`db/migration/2027-01-01_vintage_register_request_table.sql` 및 `db/migration/2027-01-01_vintage_register_request_images.sql`을 먼저 실행한다.**

- PRD는 `jpa.hibernate.ddl-auto=validate`이므로 테이블이 없으면 기동이 실패한다.
- DEV에서도 Hibernate `ddl-auto: update`가 MariaDB `ENUM`/`CHECK` 제약을 자동 생성하지 않도록 마이그레이션 SQL로 `VARCHAR(20)` 컬럼을 먼저 생성한다 (`docs/design/report.md` 동일 규칙).

---

## 2. 결정사항

| # | 결정 | 선택 | 근거 |
| :--- | :--- | :--- | :--- |
| 1 | 접수 권한 | **로그인 회원 전용 (`POST /api/v1/vintage-requests`)** | 무분별한 스팸 요청 방지 및 신청자 추적. 비로그인 사용자에게는 버튼은 노출하되 클릭 시 로그인 안내를 띄운다. |
| 2 | 개인정보 동의 검증 | **프론트 필수 체크 + 서버 `@AssertTrue` 이중 검증 + `privacy_agreed_at` 저장** | 대표님 이름·연락처는 개인정보에 해당하므로 동의 증빙 시각을 함께 기록한다. |
| 3 | 상태 저장 방식 | **`VARCHAR(20)` (`@Enumerated(STRING)` + `@JdbcTypeCode(SqlTypes.VARCHAR)`)** | 상태 추가 시 MariaDB `CHECK`/네이티브 `ENUM` 드리프트 방지. |
| 4 | 신청자 탈퇴 시 | **요청 이력 보존 (`requester_id` orphan, 조회 시 `leftJoin`)** | 기존 `report`와 동일한 규칙. 탈퇴 회원은 어드민에서 `탈퇴회원` 뱃지로 안전 표시. |
| 5 | 어드민 매장 등록 연계 | **`/admin/vintages/new` 프리필 링크 제공** | 요청 상세에서 매장명·인스타그램을 자동 채워 넣고, 요청 주소 참고 배너를 보여줘 주소 검색·좌표 변환 흐름을 그대로 활용한다. |

---

## 3. 데이터 모델

```
vintage_register_request
  request_id         PK (AUTO_INCREMENT)
  requester_id       BIGINT NOT NULL      -- 신청 회원 ID (물리 FK 없음, 탈퇴 시 orphan)
  shop_name          VARCHAR(100) NOT NULL
  address            VARCHAR(255) NOT NULL
  instagram          VARCHAR(255) NULL    -- 선택
  owner_name         VARCHAR(50) NOT NULL
  contact            VARCHAR(30) NOT NULL
  privacy_agreed     TINYINT(1) NOT NULL
  privacy_agreed_at  DATETIME(6) NOT NULL
  status             VARCHAR(20) NOT NULL -- PENDING | APPROVED | REJECTED
  admin_memo         VARCHAR(500) NULL
  ownership_proof_img_path VARCHAR(500) NULL -- 대표 소유 확인 사진 (선택 1장)
  created_at         DATETIME(6) NOT NULL
  updated_at         DATETIME(6) NOT NULL

vintage_register_request_img
  request_img_id     PK (AUTO_INCREMENT)
  request_id         BIGINT NOT NULL      -- 논리 참조 (물리 FK 없음)
  img_path           VARCHAR(500) NOT NULL
  sort_order         INT NOT NULL
  created_at         DATETIME(6) NOT NULL
  updated_at         DATETIME(6) NOT NULL
```

---

## 4. 구현된 것

- **API:** `POST /api/v1/vintage-requests` (로그인 필수)
- **도메인:** `domain/vintagerequest/` (`VintageRegisterRequest`, `VintageRegisterRequestStatus`, `VintageRegisterRequestInfo`, `VintageRegisterRequestRepository`, `VintageRegisterRequestService`)
- **인프라:** `infra/vintagerequest/` (JPA + QueryDSL + RepositoryImpl), `infra/config/swagger/api/SwaggerVintageRequestApi`
- **어드민:** `application/admin/AdminVintageRegisterRequestFacade`, `interfaces/admin/AdminVintageRegisterRequestController`, `templates/admin/vintage-requests/{list,detail}.html`, 사이드바 및 대시보드 연계
- **마이그레이션:** `db/migration/2027-01-01_vintage_register_request_table.sql`

---

## 5. 후속 계획

- 보유 기간(처리 완료 후 3개월) 경과 요청의 개인정보(`owner_name`, `contact`) 자동 파기 스케줄러 추가
- 마이페이지에서 사용자가 본인의 매장 등록 요청 내역·상태를 조회하는 기능(필요 시)
