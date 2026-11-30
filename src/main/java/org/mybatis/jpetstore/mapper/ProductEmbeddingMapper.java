/*
 *    Copyright 2010-2026 the original author or authors.
 *
 *    Licensed under the Apache License, Version 2.0 (the "License");
 *    you may not use this file except in compliance with the License.
 *    You may obtain a copy of the License at
 *
 *       https://www.apache.org/licenses/LICENSE-2.0
 *
 *    Unless required by applicable law or agreed to in writing, software
 *    distributed under the License is distributed on an "AS IS" BASIS,
 *    WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *    See the License for the specific language governing permissions and
 *    limitations under the License.
 */
package org.mybatis.jpetstore.mapper;

import java.util.List;
import java.util.Map;

import org.apache.ibatis.annotations.Param;
import org.mybatis.jpetstore.domain.Product;
import org.mybatis.jpetstore.domain.ProductMatch;

/**
 * 상품 임베딩(pgvector) 저장/검색. 벡터는 pgvector 문자열 형식 "[0.1,0.2,...]" 으로 주고받는다.
 */
public interface ProductEmbeddingMapper {

  /** 임베딩할 전체 상품 목록. */
  List<Product> getAllProducts();

  /** 저장된 임베딩 개수. */
  int countEmbeddings();

  /** 저장된 임베딩의 원문 (productid, content). 원문이 바뀐 상품만 다시 임베딩하는 데 쓴다. */
  List<Map<String, String>> getEmbeddedContents();

  /** 상품 임베딩 저장(있으면 갱신). */
  void upsertEmbedding(@Param("productId") String productId, @Param("content") String content,
      @Param("model") String model, @Param("embedding") String embedding);

  /** 질문 벡터와 코사인 거리가 가까운 순으로 상품 조회. */
  List<ProductMatch> findNearestProducts(@Param("queryVector") String queryVector, @Param("limit") int limit);

}
