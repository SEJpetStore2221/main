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

-- Existing rows remain valid. New generator calls use a stable request ID.
alter table review_ai_quiz add column if not exists generation_request_id varchar(100);
alter table review_ai_quiz add column if not exists generation_payload_hash varchar(64);
create unique index if not exists reviewAiQuizRequest on review_ai_quiz(generation_request_id);
-- This only records an explicit producer handoff; it does not create or select published quizzes.
create table if not exists review_ai_quiz_publication (
 candidateid int primary key references review_ai_quiz(candidateid) on delete cascade,
 quizid int not null unique references quiz(quizid) on delete cascade,
 candidate_version bigint not null,
 linked_at timestamp not null default current_timestamp
);
