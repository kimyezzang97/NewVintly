# 빈티지 샵 장르 (Genre) 설계

> 최종 업데이트: 2027-01-01

## 1. 목적 및 개요
- 빈티지 샵의 취급 스타일/분류(장르)를 DB 마스터 테이블로 관리한다.
- 사용자는 매장 목록/지도에서 장르 필터로 매장을 좁혀보고, 매장 상세에서 해당 매장의 장르 태그를 확인할 수 있으며, 매장 등록 요청 시에도 장르를 다중 선택할 수 있다.
- 관리자는 `/admin/genres`에서 장르 마스터(이름·노출 순서)를 추가·수정·삭제하고, `/admin/vintages/**` 및 `/admin/vintage-requests/{id}`에서 매장별 장르를 지정·검토할 수 있다.

## 2. 데이터 모델 (물리 FK 없음)
SQL 마이그레이션: [`db/migration/2027-01-01_genre_tables.sql`](../../db/migration/2027-01-01_genre_tables.sql)

| 테이블 | 주요 컬럼 | 유니크 제약 | 비고 |
| --- | --- | --- | --- |
| `genre` | `genre_id` (PK), `name` VARCHAR(30), `sort_order` INT | `uk_genre_name (name)` | 초기 17개 장르 시드 |
| `vintage_genre` | `vintage_genre_id` (PK), `vintage_id`, `genre_id` | `uk_vintage_genre (vintage_id, genre_id)` | `ConstraintMode.NO_CONSTRAINT` |
| `vintage_register_request_genre` | `request_genre_id` (PK), `request_id`, `genre_id` | `uk_vintage_register_request_genre (request_id, genre_id)` | `ConstraintMode.NO_CONSTRAINT` |

### 초기 17개 시드 장르
1. 아메카지, 2. 워크웨어, 3. 밀리터리, 4. 아웃도어, 5. 스트리트, 6. 디자이너, 7. 아메리카, 8. 유럽, 9. 일본, 10. 러블리, 11. 보헤미안, 12. 서브컬처, 13. 레트로, 14. 스포츠, 15. 바이커, 16. 리메이크, 17. 잡화

- `GenreDataInitializer` (`@Profile("!test")`)가 애플리케이션 기동 시 `genre` 테이블이 비어 있는 경우 자동으로 초기 17개 장르를 시드한다.
- PRD 환경은 `ddl-auto: validate`이므로 배포 전 `db/migration/2027-01-01_genre_tables.sql`을 선적용해야 한다.

## 3. API 명세
- `GET /api/v1/genres` (비로그인 허용): 전체 장르 목록 (`[{ genreId, name, sortOrder }]`)을 `sortOrder ASC, genreId ASC` 순으로 반환.
- `GET /api/v1/vintages`, `GET /api/v1/vintages/search`: 각 매장 항목에 `genres: [{ genreId, name, sortOrder }]` 포함 (N+1 방지를 위해 IN 절 배치 조회).
- `GET /api/v1/vintages/{vintageId}`: 매장 상세 응답에 `genres` 포함.
- `POST /api/v1/vintages`, `PUT /api/v1/vintages/{vintageId}`: 선택 파라미터 `genreIds` (최대 3개) 지원. 수정 시 `genreIds == null`이면 기존 장르 유지, 빈 리스트면 전체 해제.
- `POST /api/v1/vintage-requests`: 선택 멀티파트 파라미터 `genreIds` (최대 3개) 지원. 요청 생성 시 `vintage_register_request_genre`에 저장.

## 4. 캐시 정책
- `VintageService.getVintageList()`의 Redis 캐시 키를 `vintages_v2`로 버전 업하여 기존 캐시(장르 필드 없음)와의 역직렬화 충돌을 방지한다.
- `GenericJackson2JsonRedisSerializer` 호환을 위해 캐시 대상 외부/내부 리스트 모두 `ArrayList`로 감싸 반환한다.
- 장르 추가/수정/삭제(`GenreService`) 및 매장 등록/수정/삭제(`VintageFacade`) 시 `vintages_v2` 캐시를 전체 무효화한다.

## 5. 관리자 화면
- `/admin/genres`: 장르 목록(연결 매장 수 포함), 신규 추가, 인라인 이름·순서 수정, 삭제(연결 매장/요청 매핑 정리 후 삭제, CSRF 보호).
- `/admin/vintages/new`, `/admin/vintages/{id}/edit`: 장르 다중 체크박스 선택 UI.
- `/admin/vintages/{id}`: 매장 등록 장르 뱃지 노출.
- `/admin/vintage-requests/{id}`: 신청자가 선택한 장르 노출 및 "이 정보로 새 매장 등록" 링크에 `genreIds` 쿼리 파라미터 자동 프리필.
