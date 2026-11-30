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

-- Current moderation result only; no row means pending. Safe to reapply.
create table if not exists adminuser (
 userid varchar(80) primary key references account(userid)
);
create table if not exists review_moderation (
 reviewid int primary key references review(reviewid) on delete cascade,
 is_approved smallint not null check (is_approved in (0,1)),
 reviewed_at timestamp not null default current_timestamp,
 reviewed_by varchar(80) not null references adminuser(userid),
 rejection_reason varchar(500),
 constraint ck_review_moderation_reason check (
   (is_approved = 1 and rejection_reason is null) or
   (is_approved = 0 and rejection_reason is not null and length(trim(rejection_reason)) > 0))
);
