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

-- Sample product reviews (UTF-8).
-- Runs after 01-jpetstore-schema.sql and 02-jpetstore-dataload.sql (docker-entrypoint-initdb.d order).
-- reviewid and createdat are filled automatically.

-- FI-SW-01 (Angelfish): 평균 4.0
INSERT INTO review (productid, userid, star, content) VALUES ('FI-SW-01', 'j2ee', 5, '색이 정말 예쁘고 건강하게 잘 자라요.');
INSERT INTO review (productid, userid, star, content) VALUES ('FI-SW-01', 'ACID', 3, '예쁘긴 한데 수질 관리가 생각보다 까다로워요.');

-- K9-BD-01 (Bulldog): 평균 3.0
INSERT INTO review (productid, userid, star, content) VALUES ('K9-BD-01', 'ACID', 4, '순하고 사람을 잘 따라요. 산책은 짧게 자주 해 주세요.');
INSERT INTO review (productid, userid, star, content) VALUES ('K9-BD-01', 'j2ee', 2, '더위를 많이 타서 여름에 에어컨이 꼭 필요해요.');

-- FL-DSH-01 (Manx)
INSERT INTO review (productid, userid, star, content) VALUES ('FL-DSH-01', 'ACID', 5, '얌전하고 애교가 많아요. 첫 고양이로 추천합니다.');

-- AV-CB-01 (Amazon Parrot)
INSERT INTO review (productid, userid, star, content) VALUES ('AV-CB-01', 'j2ee', 4, '말을 금방 따라 해요. 소리가 커서 아파트라면 참고하세요.');