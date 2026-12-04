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

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mybatis.jpetstore.domain.ProductMatch;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.transaction.annotation.Transactional;

/**
 * pgvector 저장/검색 SQL 검증 (실제 Voyage API 는 호출하지 않고 손으로 만든 1024차원 벡터 사용).
 */
@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = MapperTestContext.class)
@Transactional
class ProductEmbeddingMapperTest {

  @Autowired
  private ProductEmbeddingMapper mapper;

  /** index 위치만 1 인 단위 벡터. */
  private static String unitVector(int index) {
    StringBuilder sb = new StringBuilder("[");
    for (int i = 0; i < 1024; i++) {
      if (i > 0) {
        sb.append(',');
      }
      sb.append(i == index ? '1' : '0');
    }
    return sb.append(']').toString();
  }

  @Test
  void getAllProducts() {
    assertThat(mapper.getAllProducts()).hasSize(16);
  }

  @Test
  void upsertAndFindNearest() {
    mapper.upsertEmbedding("K9-BD-01", "bulldog", "test-model", unitVector(0));
    mapper.upsertEmbedding("FI-SW-01", "angelfish", "test-model", unitVector(1));
    // 같은 상품은 갱신되어야 한다
    mapper.upsertEmbedding("FI-SW-01", "angelfish v2", "test-model", unitVector(2));

    assertThat(mapper.countEmbeddings()).isEqualTo(2);

    List<ProductMatch> matches = mapper.findNearestProducts(unitVector(0), 2);
    assertThat(matches).hasSize(2);
    assertThat(matches.get(0).getProductId()).isEqualTo("K9-BD-01");
    assertThat(matches.get(0).getName()).isEqualTo("Bulldog");
    assertThat(matches.get(0).getCategoryId()).isEqualTo("DOGS");
    assertThat(matches.get(0).getSimilarity()).isEqualTo(1.0);
    assertThat(matches.get(1).getSimilarity()).isEqualTo(0.0);
  }

}
