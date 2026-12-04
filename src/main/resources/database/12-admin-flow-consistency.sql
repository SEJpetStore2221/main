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

-- Preserve legacy records. Backfilled names are current reference values, not reconstructed historical facts.
ALTER TABLE product ADD COLUMN IF NOT EXISTS content_version bigint NOT NULL DEFAULT 0;
ALTER TABLE product ADD COLUMN IF NOT EXISTS quiz_review_required boolean NOT NULL DEFAULT false;
ALTER TABLE quiz ADD COLUMN IF NOT EXISTS origin varchar(20) NOT NULL DEFAULT 'BASE';
UPDATE quiz SET origin='REVIEW_AI' WHERE quizid IN (SELECT quizid FROM review_ai_quiz_publication);
CREATE SEQUENCE IF NOT EXISTS published_quiz_id_seq;
SELECT setval('published_quiz_id_seq',greatest(coalesce((SELECT max(quizid) FROM quiz),1),(SELECT last_value FROM published_quiz_id_seq)),true);
ALTER TABLE quiz ALTER COLUMN quizid SET DEFAULT nextval('published_quiz_id_seq');
ALTER TABLE review_ai_quiz ADD COLUMN IF NOT EXISTS product_content_version bigint NOT NULL DEFAULT 0;
ALTER TABLE lineitem ADD COLUMN IF NOT EXISTS productid_snapshot varchar(10);
ALTER TABLE lineitem ADD COLUMN IF NOT EXISTS productname_snapshot varchar(80);
ALTER TABLE lineitem ADD COLUMN IF NOT EXISTS optionname_snapshot varchar(500);
ALTER TABLE lineitem ADD COLUMN IF NOT EXISTS snapshot_captured boolean NOT NULL DEFAULT false;
UPDATE lineitem l SET productid_snapshot=i.productid,productname_snapshot=p.name,
 optionname_snapshot=concat_ws(' ',i.attr1,i.attr2,i.attr3,i.attr4,i.attr5)
 FROM item i JOIN product p ON p.productid=i.productid WHERE l.itemid=i.itemid AND l.productid_snapshot IS NULL;
ALTER TABLE quiz_result ADD COLUMN IF NOT EXISTS question_snapshot jsonb;
UPDATE quiz_result r SET question_snapshot=jsonb_build_object('productName',p.name,'question',q.question,
 'choice1',q.choice1,'choice2',q.choice2,'choice3',q.choice3,'choice4',q.choice4,'answer',q.answer,'explanation',q.explanation)
 FROM quiz q JOIN product p ON p.productid=q.productid WHERE r.quizid=q.quizid AND r.question_snapshot IS NULL;
ALTER TABLE admin_inventory_event ADD COLUMN IF NOT EXISTS event_type varchar(20) NOT NULL DEFAULT 'MANUAL';
ALTER TABLE admin_inventory_event ADD COLUMN IF NOT EXISTS orderid int REFERENCES orders(orderid);
CREATE INDEX IF NOT EXISTS inventory_event_order ON admin_inventory_event(orderid);
