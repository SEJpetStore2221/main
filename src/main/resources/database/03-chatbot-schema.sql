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

-- AI 챗봇용 스키마 (pgvector)
-- 임베딩 모델: Voyage AI voyage-4-lite, 1024차원 (VoyageEmbeddingClient.DIMENSION 과 맞춰야 함)
-- 기존 DB 볼륨에는 자동 적용되지 않음 → docker compose down -v 후 다시 up

create extension if not exists vector;

-- 상품 설명 임베딩. 챗봇 첫 질문 시 비어 있으면 자동으로 채운다(ChatbotService).
create table product_embedding (
    productid varchar(10) not null,
    content text not null,
    model varchar(40) not null,
    embedding vector(1024) not null,
    updated_at timestamp not null default now(),
    constraint pk_product_embedding primary key (productid),
    constraint fk_product_embedding_1 foreign key (productid)
        references product (productid) on delete cascade
);

-- [구매자 후기 질문 기능] 후기 원문 + 임베딩. 후기 작성/검색 기능 구현 시 사용 (현재는 테이블만 준비)
create table product_review (
    reviewid serial not null,
    productid varchar(10) not null,
    userid varchar(80) not null,
    rating int not null check (rating between 1 and 5),
    content text not null,
    embedding vector(1024) null,
    created_at timestamp not null default now(),
    constraint pk_product_review primary key (reviewid),
    constraint fk_product_review_1 foreign key (productid)
        references product (productid) on delete cascade,
    constraint fk_product_review_2 foreign key (userid)
        references account (userid)
);

create index product_review_product on product_review (productid);
