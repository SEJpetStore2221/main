# 관리자 후기 검수 (PR 1)

## 기존 DB 적용 (데이터 유지)
```sh
docker compose exec -T db psql -v ON_ERROR_STOP=1 -U jpetstore -d jpetstore < src/main/resources/database/06-review-moderation-schema.sql
```
신규 DB는 Docker 초기화 시 06 스크립트가 자동 적용됩니다. 기존 DB에는 위 명령을 실행하세요.

## 관리자 등록
기존 회원 ID를 운영자가 명시적으로 등록합니다. 기본 관리자나 공개 비밀번호는 만들지 않습니다.
```sql
INSERT INTO adminuser(userid) VALUES ('기존회원ID') ON CONFLICT DO NOTHING;
```
등록한 회원으로 로그인 후 `/jpetstore/admin/reviews`에 접속합니다.
관리자 권한은 모든 조회·처리 요청에서 DB로 검사합니다.

## 계약
- review_moderation 행 없음: 대기 / is_approved=1: 통과 / 0: 반려.
- 반려 사유 필수(최대 500자). 현재 결과만 저장하고 변경 시 덮어씁니다.
- 후기 노출과 작성은 기존대로 유지. 삭제 시 검수 기록은 FK cascade로 삭제됩니다.
- 같은 후기 처리는 행 잠금으로 직렬화합니다. 동일한 결과의 재요청은 무시하고 검수 시각을 유지합니다. 반대 결과로 변경하면 최종 검수자·시각을 갱신합니다.
- AI 담당자는 review JOIN review_moderation ON reviewid 후 is_approved=1 조건을 사용합니다.
- AI 생성·10개 집계·퀴즈 출제·퀴즈 검수는 이 PR 범위에 포함하지 않습니다.

## 목록 UI
번호 오름차순 기본, 정렬 즉시 적용. 상품명·작성자·후기 내용 검색(100자 이내), 검색어는 상태 탭·정렬·페이지 이동 시 유지됩니다. 동일 상태 버튼은 비활성화하며 처리 후 일회성 완료 메시지를 표시합니다.

## 검수 충돌 방지 추가 적용
기존 DB에는 06 다음에 다음 SQL을 적용합니다. 기존 데이터는 유지됩니다.
```sh
docker compose exec -T db psql -v ON_ERROR_STOP=1 -U jpetstore -d jpetstore < src/main/resources/database/07-review-moderation-version.sql
```
검수 폼의 version과 현재 버전이 다르면 저장하지 않고 재확인을 안내합니다. 결과 변경 때만 version이 증가합니다.
일반 화면의 관리자 진입 링크는 매 요청의 DB 권한 확인 결과로 표시합니다. 실제 관리자 요청에도 권한 검사를 유지합니다.
처리 후 페이지는 유지하고 목록이 줄어들면 마지막 유효 페이지로 보정합니다. 오류 시 입력 사유를 일회성 메시지로 복원합니다.

## 관리자 공통 구조
- 진입 링크: `/admin/` → 현재는 `/admin/reviews`로 리다이렉트.
- `/admin`, `/admin/**` 전체에 AdminAccessInterceptor 적용. 미로그인은 로그인 화면, 비관리자는 403.
- 관리자 권한은 AdminAccessService / AdminAccessMapper에서 관리하며 서비스의 쓰기 권한 검사도 유지합니다.
- 관리자 전용 JSP: `admin/common/IncludeTop.jsp`, `IncludeBottom.jsp`. 공통 스타일: `admin.css`.
- 새 관리자 화면은 adminSection, adminTitle, 선택적으로 adminStylesheet를 모델에 넣고 공통 JSP를 포함합니다.
- PR 2에서 `/admin/quizzes` 컨트롤러·메뉴를 추가합니다. 현재 퀴즈 메뉴는 노출하지 않습니다.
- Shopify 공통 메뉴 구조와 Django의 별도 /admin/ 진입·권한 구조를 참고했습니다.

## 후기 상세 검수
목록은 번호·상품·작성자·상태·검수 버튼으로 구성합니다. `/admin/reviews/{reviewId}`에서 원문·별점·작성일·검수 정보와 처리 폼을 확인합니다. 목록으로 돌아갈 때 검색·정렬·페이지를 유지하며, 처리 오류는 상세 화면에서 입력 사유와 함께 표시합니다. 관리자 로고는 `/admin/`, 상품 화면 이동은 별도 링크입니다. 공통 CSS에는 배포 버전을 붙여 구버전 캐시를 갱신합니다.
