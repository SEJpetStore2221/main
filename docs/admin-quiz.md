# 후기 기반 AI 퀴즈 검수 (PR 2)

## 범위와 저장 구조
검수 대상은 **후기를 근거로 AI가 만든 후보**뿐입니다. 기존 `quiz`와 향후 수동·다른 방식으로 추가하는 문제는 대상이 아닙니다.
현재 dev에는 후기 AI 생성·저장 기능이 없으므로 후보를 `review_ai_quiz`에 별도로 보관합니다. 후보 등록·통과 시에도 기존 `quiz`에는 쓰지 않아 미검수 문제의 출제를 막습니다.
- `review_ai_quiz`: 후기 AI 후보의 문제·보기·정답·해설.
- `review_ai_quiz_source`: 생성 근거 후기의 ID와 당시 작성자·내용·시각 스냅샷. 원본 삭제 시 연결만 NULL, 근거 내용은 유지.
- `quiz_moderation`: 후보별 현재 결과. 행 없음=대기, 1=통과, 0=반려. 검수자·시각·사유·동시 처리 버전 포함.
`quiz_moderation.candidateid`는 **기존 quiz.quizid가 아니라 후기 AI 후보 번호**입니다.

## 기존 DB 적용 (데이터 유지)
06·07 적용 후 실행합니다. 신규 Docker 볼륨은 08도 자동 적용합니다.
```sh
docker compose exec -T db psql -v ON_ERROR_STOP=1 -U jpetstore -d jpetstore < src/main/resources/database/08-review-ai-quiz-schema.sql
```
관리자 등록 방법은 `docs/admin-review.md`와 같습니다. `/admin/quizzes`에서 검수합니다.
실제 AI 생성 후보가 없으면 빈 목록이 정상입니다. 운영용 가짜 후보는 자동 삽입하지 않습니다.

## 생성 담당자 연결 계약
AI 호출·후기 10개 집계·자동 생성·출제는 이 PR에 포함하지 않습니다.
후기 기반 AI 생성 담당자는 Spring bean인 `ReviewQuizCandidateService`를 주입받고 다음을 호출합니다.
```java
int candidateId = reviewQuizCandidateService.submit(candidate, sourceReviewIds);
```
`candidate`는 `ReviewQuizCandidate`이며 상품 ID, 문제, 보기 4개, 정답(1~4), 해설을 넣습니다. 반환 번호는 후보 ID입니다.
같은 상품의 통과 후기만 근거로 허용하며 후보와 근거를 한 트랜잭션으로 저장합니다. 근거는 실제로 사용한 후기 ID를 전달합니다. 10개 임계값은 생성 담당자의 정책이며 이 서비스가 생성 시점을 결정하지 않습니다.
생성 이후에는 후보 내용과 근거를 직접 수정하지 않습니다. 내용이 바뀌면 새 후보로 제출합니다.
출제 담당자는 `getApprovedByProduct(productId)`로 통과한 후보를 읽어 기존 출제 구조에 연결합니다. 이 PR은 기존 기본 3개+후기 1개 출제 로직을 바꾸지 않습니다.
후기 원본이 나중에 반려·삭제되면 상세에서 현재 상태와 당시 내용을 함께 보여주며, 후보 검수 결과를 자동 변경하지 않습니다.

## 화면과 검증
후기 검수와 같은 검색·번호 오름차순 기본·페이지 유지·상세 검수·오류 사유 복원·중복 처리·버전 충돌 검사를 적용합니다.
일반 회원은 403, 미로그인은 로그인 화면으로 이동합니다. 공통 /admin/** 인터셉터와 CSRF 검사를 사용합니다.
