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
- 같은 후기 처리는 행 잠금으로 직렬화하며 마지막으로 처리한 결과가 현재 결과입니다.
- AI 담당자는 review JOIN review_moderation ON reviewid 후 is_approved=1 조건을 사용합니다.
- AI 생성·10개 집계·퀴즈 출제·퀴즈 검수는 이 PR 범위에 포함하지 않습니다.
