# 후기 기반 AI 퀴즈 검수 (PR 2)

## 범위와 저장 구조
검수 대상은 **후기를 근거로 AI가 만든 후보**뿐입니다. 기존 `quiz`와 향후 수동·다른 방식으로 추가하는 문제는 대상이 아닙니다.
최신 dev의 `ReviewQuizGenerationService`가 만든 후보를 `review_ai_quiz`에 보관합니다. 검수 전에는 출제하지 않으며, 사용자 퀴즈 구성 시 현재 유효한 승인 후보만 출제용 `quiz`로 연결합니다. 최신 연결 명세는 `docs/admin-flow-integration.md`를 따릅니다.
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
초기 PR2 이후 최신 dev의 생성기와 구매 전 출제가 연결되었습니다. 생성은 관리자 버튼으로 요청하며 미사용 승인 후기 3개 이상이 기준입니다.
후기 기반 AI 생성 담당자는 Spring bean인 `ReviewQuizCandidateService`를 주입받고 다음을 호출합니다.
```java
int candidateId = reviewQuizCandidateService.submit(generationRequestId, candidate, sourceReviewIds);
```
`candidate`는 `ReviewQuizCandidate`이며 상품 ID, 문제, 보기 4개, 정답(1~4), 해설을 넣습니다. 반환 번호는 후보 ID입니다.
같은 상품의 통과 후기만 근거로 허용하며 후보와 근거를 한 트랜잭션으로 저장합니다. 근거는 실제로 사용한 후기 ID를 전달합니다. 3개 임계값은 최신 dev 생성기의 정책이며 접수 서비스는 생성 시점을 결정하지 않습니다.
생성 이후에는 후보 내용과 근거를 직접 수정하지 않습니다. 내용이 바뀌면 새 후보로 제출합니다.
출제 담당자는 `getApprovedByProduct(productId)`로 통과한 후보를 읽어 기존 출제 구조에 연결합니다. 현재 구매 전 퀴즈는 기본 3개와 유효한 후기 AI 1개(있을 때)로 구성합니다.
후기 원본이 나중에 반려·삭제되면 상세에서 현재 상태와 당시 내용을 함께 보여주며, 후보 검수 결과를 자동 변경하지 않습니다.

## 화면과 검증
후기 검수와 같은 검색·번호 오름차순 기본·페이지 유지·상세 검수·오류 사유 복원·중복 처리·버전 충돌 검사를 적용합니다.
일반 회원은 403, 미로그인은 로그인 화면으로 이동합니다. 공통 /admin/** 인터셉터와 CSRF 검사를 사용합니다.

## PR 2 보완: 생성 재시도와 출제 연결
기존 DB는 08 다음에 09를 적용합니다. 데이터는 유지됩니다.
```sh
docker compose exec -T db psql -v ON_ERROR_STOP=1 -U jpetstore -d jpetstore < src/main/resources/database/09-review-ai-quiz-handoff.sql
```
### 생성 담당자
- 문제 하나마다 안정적인 `generationRequestId`(1~100자, 예: UUID)를 생성하고 재시도할 때 같은 ID를 사용합니다.
- 동일 ID + 동일 문제·근거 ID 집합은 동일 candidateId를 반환합니다. 근거 ID의 순서·중복은 결과에 영향을 주지 않습니다.
- 동일 ID에 다른 내용을 보내면 오류입니다. 별도 생성 결과나 수정본은 새 요청 ID를 사용합니다.
- DB unique 제약과 ON CONFLICT로 동시에 재시도해도 후보·근거를 중복 저장하지 않습니다.
- 기존 2인자 submit도 유지합니다. 이 경우 내용·근거 ID의 SHA-256에서 요청 ID를 만들어 정확히 같은 입력을 중복 등록하지 않습니다.
- 응답 재시도는 원본 후기가 나중에 반려·삭제돼도 이미 저장된 같은 후보 번호를 반환합니다. 과거 스냅샷은 바꾸지 않습니다.
### 출제 담당자
후보 번호와 출제 문제 번호는 서로 다릅니다. 출제 문제 생성과 다음 호출을 **같은 Spring 트랜잭션**으로 묶습니다.
```java
// approvedCandidate는 getApprovedByProduct로 조회한 후보입니다.
// quizId는 출제 담당자가 동일 내용으로 quiz에 저장하여 얻은 번호입니다.
reviewQuizCandidateService.linkPublishedQuiz(
    approvedCandidate.getCandidateId(), quizId, approvedCandidate.getVersion());
```
- 연결 시 현재 통과 여부·검수 버전과 상품·문제·보기·정답·해설의 일치를 확인합니다.
- 후보당 출제 문제 하나, 출제 문제당 후보 하나만 연결됩니다. 기존 기본·수동 퀴즈를 자동 분류하지 않습니다.
- 후기 기반 1문제의 출제 후보 ID는 `getEligiblePublishedQuizIds(productId)`로 조회합니다. 출제 시점에 다시 조회하고 결과를 장기 캐시하지 않습니다.
- 반려되거나 검수 버전이 바뀌면 즉시 조회 대상에서 제외됩니다. 재통과 후에는 사용자 퀴즈 구성 시 새 버전으로 재연결됩니다.
- 연결된 quiz 내용이 직접 변경되어도 동일성 검사를 통과하지 못해 조회 대상에서 제외됩니다.
- 현재 `QuizService`가 위 계약을 소비하며, 구매 시 유효성을 다시 확인하고 주문과 퀴즈 결과를 한 트랜잭션으로 저장합니다.
### 검수 화면
근거의 현재 상태가 통과가 아니면 상단 경고와 개별 강조를 표시합니다. 삭제되지 않은 원본은 새 창에서 확인할 수 있으며 당시 작성 시각도 표시합니다.
근거 후기는 접기·펼치기를 제공하고 첫 후기와 상태 변경 후기는 기본으로 펼칩니다. 처리 폼은 긴 화면에서도 접근할 수 있도록 상단 고정하며 높이가 낮은 화면에서는 일반 배치합니다.
상태·정렬·검색·반려 사유·버전 검증과 페이지·CSRF 초기화 코드는 후기/퀴즈 공통 유틸리티로 분리했습니다.
