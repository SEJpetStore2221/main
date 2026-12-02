# 상품 관리 · 매출 통계 · 관리자 대시보드

## 메뉴와 범위

- `/admin/`: 관리자 기본 진입 화면. 기간별 주문 금액·주문 수·판매 수량·평균 주문 금액, 현재 배송 준비·품절·부족·검수 대기·판매 중 상품 현황과 바로가기.
- `/admin/products`: 상품 검색, 카테고리/판매 상태 필터, 상품명/번호 정렬, 20건 단위 페이지 이동.
- `/admin/products/new`: 상품과 첫 옵션, 초기 재고를 한 번에 등록. 신규 상품의 기본 상태는 판매 중지.
- `/admin/products/{productId}`: 이름·카테고리·설명·판매 상태 수정, 옵션 등록 및 옵션명/판매 가격 수정, 최근 변경 이력 100건. 재고는 기존 재고 관리로 연결.
- `/admin/sales`: 오늘/7일/30일/직접 선택 기간(최대 366일), 일별 금액 차트와 상세 표, 상품별 판매 수량·주문 수·금액 순위 및 페이지 이동.

상품/옵션 번호는 등록 후 변경하지 않습니다. 삭제 대신 판매 중지로 기존 주문·후기·퀴즈 및 통계를 보존합니다. 신규 상품은 구매 전 퀴즈 준비를 담당자와 확인한 뒤 판매를 시작합니다. 기본 퀴즈 3개 이상과 필요한 재검수 확인이 판매 시작의 서버 조건입니다. 현재 연결 명세는 `docs/admin-flow-integration.md`를 참고하세요.

## 집계 기준

실제 결제 API가 없으므로 통계는 **접수된 주문 기준**이며 결제 완료 매출·순이익·환불 반영 매출이 아닙니다. 통화는 기존 JPetStore의 USD입니다.

- 주문 금액/평균: 해당 기간의 `orders.totalprice`를 주문별로 한 번씩 집계.
- 판매 수량: 해당 주문들의 `lineitem.quantity` 합계.
- 상품별 금액: 주문 당시 `lineitem.unitprice × quantity`. 현재 가격을 수정해도 과거 금액은 바뀌지 않습니다.
- 상품별 주문 수: 같은 상품의 옵션이 여러 개 포함되어도 주문 한 건으로 집계.
- 상품명/카테고리는 현재 상품 정보 기준입니다. 상품-옵션 연결은 변경하지 않습니다.
- 시작일 00:00 이상, 종료일 다음 날 00:00 미만. 기존 `orderdate`는 시간대 없는 timestamp이므로 저장된 날짜/시간을 기준으로 조회하며, 기본 조회 날짜는 Asia/Seoul입니다.
- 일별 표에는 주문 없는 날짜도 0으로 표시합니다. 주문 금액과 상품 금액은 배송비·할인 등이 향후 도입되면 달라질 수 있습니다.
- 통계와 현재 업무 건수는 한 읽기 전용 REPEATABLE_READ 트랜잭션으로 조회합니다. 업무 건수는 선택 기간과 무관한 현재 전체 상태입니다.

## 마이그레이션

기존 DB에는 번호 순서대로 적용합니다. 기존 데이터를 지우지 않으며 반복 실행할 수 있습니다. 새 Docker DB는 초기화 시 자동 적용합니다.

```bash
docker compose exec -T db psql -v ON_ERROR_STOP=1 -1 -U jpetstore -d jpetstore < src/main/resources/database/10-admin-operations.sql
docker compose exec -T db psql -v ON_ERROR_STOP=1 -1 -U jpetstore -d jpetstore < src/main/resources/database/11-admin-catalog.sql
```

11번은 `product.active`, `product.version`, `admin_product_event`와 조회용 인덱스를 추가합니다. 기존 상품은 판매 중 상태로 유지합니다. API 키를 추가할 필요는 없습니다.

## 기존 코드와 연결한 부분

- Product/Item 조회에 판매 상태를 연결하고 ProductMapper의 2차 캐시를 제거하여 상품/가격 수정이 최신 값으로 보이게 합니다.
- 판매 중지 상품은 카테고리·검색·전체 옵션 목록 및 챗봇 임베딩 추천에서 제외됩니다. 기존 상품 상세 주소는 후기 조회를 위해 유지하되 판매 옵션을 표시하지 않습니다.
- 일반 장바구니와 챗봇 장바구니 모두 판매 상태를 확인합니다. 이미 담긴 상품의 수량을 늘릴 때도 다시 확인합니다.
- `OrderService.insertOrder`는 상품/옵션 공유 잠금 아래 현재 판매 상태·단가와 세션 주문의 단가를 비교합니다. 판매 중지 또는 가격 변경 시 주문을 만들지 않고 장바구니에서 삭제 후 다시 담도록 안내합니다. 관리자 수정은 같은 상품을 잠가 주문 확정 도중 가격/판매 상태가 바뀌는 일을 방지합니다.
- 기존 주문 상세와 구매 당시 가격, 후기/퀴즈 데이터는 보존합니다. 상품 수정이 기존 퀴즈 문구를 자동 수정하지 않습니다.
- 신규/수정 상품 정보의 임베딩 갱신은 기존 챗봇의 변경 감지 색인 절차를 사용합니다. 이 관리자 기능이 외부 AI API를 직접 호출하지 않습니다.
- 모든 관리 요청은 서버 관리자 권한 검사, 모든 변경 요청은 POST+CSRF를 요구합니다. 상품·옵션·재고 등록과 이력은 하나의 트랜잭션이고, 버전 검사로 오래된 화면의 덮어쓰기를 차단합니다.
- 상품/옵션명에 HTML 태그를 허용하지 않습니다. 새 설명은 일반 텍스트로 저장합니다. 기존 설명의 이미지 마크업은 내용을 변경하지 않았을 때 유지합니다.

## 검증

PostgreSQL 통합 테스트에서 상품 등록/중복 옵션 롤백, 판매 중지와 재개, 과거 구매 가격 보존, 오래된 주문 가격 거절, 같은 상품의 여러 옵션 집계, 날짜 경계/빈 기간, 관리자 권한, 동시 편집 및 이력 저장 실패 시 롤백을 확인합니다. 실제 브라우저에서는 등록·수정·옵션 추가·판매 전환·사용자 목록 반영·오류 입력 유지·대시보드/통계·390px 화면을 확인합니다.

## 참고한 구성

- 상품 관리: https://help.shopify.com/en/manual/products/add-update-products/
- 판매 상태: https://help.shopify.com/en/manual/products/product-status
- 매출 통계: https://help.shopify.com/en/manual/reports-and-analytics/shopify-reports/report-types/default-reports/sales-report
- 대시보드: https://help.shopify.com/en/manual/reports-and-analytics/shopify-reports/overview-dashboard/
