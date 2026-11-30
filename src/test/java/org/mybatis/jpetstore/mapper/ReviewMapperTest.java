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
import org.mybatis.jpetstore.domain.Review;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.transaction.annotation.Transactional;

@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = MapperTestContext.class)
@Transactional
class ReviewMapperTest {

  @Autowired
  private ReviewMapper mapper;

  @Test
  void getReviewListByProduct() {
    List<Review> reviewList = mapper.getReviewListByProduct("FI-SW-01");

    assertThat(reviewList).hasSize(2);
    assertThat(reviewList).allSatisfy(review -> {
      assertThat(review.getProductId()).isEqualTo("FI-SW-01");
      assertThat(review.getCreatedAt()).isNotNull();
    });
    assertThat(reviewList).extracting(Review::getUserId).containsExactlyInAnyOrder("j2ee", "ACID");
  }

  @Test
  void getReviewListByProductWithoutReviews() {
    assertThat(mapper.getReviewListByProduct("FI-SW-02")).isEmpty();
  }

  @Test
  void getAverageStarByProduct() {
    assertThat(mapper.getAverageStarByProduct("FI-SW-01")).isEqualTo(4.0);
    assertThat(mapper.getAverageStarByProduct("K9-BD-01")).isEqualTo(3.0);
    assertThat(mapper.getAverageStarByProduct("FI-SW-02")).isNull();
  }

  @Test
  void getReview() {
    Review review = mapper.getReview(3);

    assertThat(review.getProductId()).isEqualTo("K9-BD-01");
    assertThat(review.getUserId()).isEqualTo("ACID");
    assertThat(review.getStar()).isEqualTo(4);
    assertThat(mapper.getReview(999)).isNull();
  }

  @Test
  void insertReview() {
    Review review = new Review();
    review.setProductId("FI-SW-02");
    review.setUserId("j2ee");
    review.setStar(4);
    review.setContent("테스트 리뷰");

    mapper.insertReview(review);

    List<Review> reviewList = mapper.getReviewListByProduct("FI-SW-02");
    assertThat(reviewList).hasSize(1);
    Review saved = reviewList.get(0);
    assertThat(saved.getUserId()).isEqualTo("j2ee");
    assertThat(saved.getStar()).isEqualTo(4);
    assertThat(saved.getContent()).isEqualTo("테스트 리뷰");
    assertThat(saved.getCreatedAt()).isNotNull();
    assertThat(mapper.getAverageStarByProduct("FI-SW-02")).isEqualTo(4.0);
  }

  @Test
  void deleteReview() {
    mapper.deleteReview(1);

    assertThat(mapper.getReview(1)).isNull();
    assertThat(mapper.getReviewListByProduct("FI-SW-01")).hasSize(1);
    assertThat(mapper.getAverageStarByProduct("FI-SW-01")).isEqualTo(3.0);
  }

}