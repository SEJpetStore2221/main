--
--    Copyright 2010-2026 the original author or authors.
--
--    Licensed under the Apache License, Version 2.0 (the "License");
--    you may not use this file except in compliance with the License.
--    You may obtain a copy of the License at
--
--       https://www.apache.org/licenses/LICENSE-2.0
--
--    Unless required by applicable law or agreed to in writing, software
--    distributed under the License is distributed on an "AS IS" BASIS,
--    WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
--    See the License for the specific language governing permissions and
--    limitations under the License.
--

-- 관리자 AI 챗봇 시연용 재고. 모든 재고가 10000개 안팎이면 "지금 주문해야 하는 재고"가 하나도 나오지 않는다.
-- 테스트가 쓰지 않는 두 품목만 "부족"(10개 이하)으로 낮춘다: EST-4 코이(Spotted) 3개, EST-26 치와와(Adult Male) 5개.
-- 이미 그보다 적으면 건드리지 않으므로 여러 번 실행해도 된다. 바꾼 내역은 재고 관리 화면의 변경 이력에 남는다.
WITH demo(itemid, qty) AS (VALUES ('EST-4', 3), ('EST-26', 5)),
old AS (
 SELECT v.itemid, v.qty AS previous_qty, d.qty AS next_qty
 FROM inventory v JOIN demo d ON d.itemid = v.itemid
 WHERE v.qty > d.qty
),
changed AS (
 UPDATE inventory v SET qty = o.next_qty, version = v.version + 1
 FROM old o WHERE v.itemid = o.itemid
 RETURNING v.itemid
)
INSERT INTO admin_inventory_event (itemid, previous_qty, next_qty, actor, reason)
SELECT o.itemid, o.previous_qty, o.next_qty, 'system', '관리자 AI 챗봇 시연용 재고 (13-admin-assistant-demo-stock.sql)'
FROM old o JOIN changed c ON c.itemid = o.itemid;
