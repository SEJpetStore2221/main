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

-- Only review-based AI candidates belong here. Existing/future manual quizzes stay in quiz.
create table if not exists review_ai_quiz (
 candidateid serial primary key,
 productid varchar(10) not null references product(productid),
 question varchar(255) not null check (length(trim(question)) > 0),
 choice1 varchar(255) not null check (length(trim(choice1)) > 0),
 choice2 varchar(255) not null check (length(trim(choice2)) > 0),
 choice3 varchar(255) not null check (length(trim(choice3)) > 0),
 choice4 varchar(255) not null check (length(trim(choice4)) > 0),
 answer int not null check (answer between 1 and 4),
 explanation varchar(500) not null check (length(trim(explanation)) > 0),
 created_at timestamp not null default current_timestamp
);
create index if not exists reviewAiQuizProd on review_ai_quiz(productid);
create table if not exists review_ai_quiz_source (
 candidateid int not null references review_ai_quiz(candidateid) on delete cascade,
 original_reviewid int not null,
 reviewid int references review(reviewid) on delete set null,
 source_author varchar(80) not null,
 source_content varchar(255) not null,
 source_created_at timestamp,
 primary key(candidateid, original_reviewid)
);
create index if not exists reviewAiQuizSourceReview on review_ai_quiz_source(reviewid);
create table if not exists quiz_moderation (
 candidateid int primary key references review_ai_quiz(candidateid) on delete cascade,
 is_approved smallint not null check(is_approved in (0,1)),
 reviewed_at timestamp not null default current_timestamp,
 reviewed_by varchar(80) not null references adminuser(userid),
 rejection_reason varchar(500),
 version bigint not null default 1,
 constraint ck_quiz_moderation_reason check (
  (is_approved=1 and rejection_reason is null) or
  (is_approved=0 and rejection_reason is not null and length(trim(rejection_reason)) > 0))
);
