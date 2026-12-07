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

import org.apache.ibatis.annotations.Param;
import org.mybatis.jpetstore.domain.Review;

/**
 * The Interface ReviewMapper.
 */
public interface ReviewMapper {

  List<Review> getReviewListByProduct(String productId);

  /** 한 회원이 쓴 후기 (최신순). 챗봇의 "내 리뷰" 질문에서 로그인한 본인 것만 조회한다. */
  List<Review> getReviewListByUser(String userId);

  Double getAverageStarByProduct(String productId);

  Review getReview(int reviewId);

  void insertReview(Review review);

  void deleteReview(int reviewId);

  int countReviewsByUser(@Param("userId") String userId, @Param("productId") String productId);

  List<String> getProductIdsReadyForQuiz(int minCount);

  List<Review> getUnusedApprovedReviews(@Param("productId") String productId, @Param("limit") int limit);
}
