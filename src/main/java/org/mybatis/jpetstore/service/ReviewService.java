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
package org.mybatis.jpetstore.service;

import java.util.List;

import org.mybatis.jpetstore.domain.Review;
import org.mybatis.jpetstore.mapper.ReviewMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReviewService {

  private final ReviewMapper reviewMapper;

  public ReviewService(ReviewMapper reviewMapper) {
    this.reviewMapper = reviewMapper;
  }

  public List<Review> getReviewListByProduct(String productId) {
    return reviewMapper.getReviewListByProduct(productId);
  }

  public Double getAverageStarByProduct(String productId) {
    return reviewMapper.getAverageStarByProduct(productId);
  }

  @Transactional
  public void addReview(Review review) {
    if (review.getStar() < 1 || review.getStar() > 5) {
      throw new IllegalArgumentException("별점은 1~5 사이여야 합니다.");
    }

    if (review.getContent() == null || review.getContent().trim().isEmpty()) {
      throw new IllegalArgumentException("내용은 비어있어서는 안됩니다.");
    }

    if (review.getContent().length() > 255) {
      throw new IllegalArgumentException("내용은 255자 이하여야합니다.");
    }

    reviewMapper.insertReview(review);
  }

  @Transactional
  public void deleteReview(int reviewId, String userId) {
    Review review = reviewMapper.getReview(reviewId);

    if (review == null) {
      throw new IllegalArgumentException("리뷰가 없습니다.");
    }

    if (!review.getUserId().equals(userId)) {
      throw new IllegalArgumentException("작성자가 아닙니다.");
    }

    reviewMapper.deleteReview(reviewId);
  }

}
