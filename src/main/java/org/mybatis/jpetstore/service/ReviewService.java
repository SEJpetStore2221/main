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

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.mybatis.jpetstore.domain.PurchasedAnimal;
import org.mybatis.jpetstore.domain.Review;
import org.mybatis.jpetstore.mapper.ReviewMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReviewService {

  private final ReviewMapper reviewMapper;
  private final QuizService quizService;

  public ReviewService(ReviewMapper reviewMapper, QuizService quizService) {
    this.reviewMapper = reviewMapper;
    this.quizService = quizService;
  }

  public List<Review> getReviewListByProduct(String productId) {
    return reviewMapper.getReviewListByProduct(productId);
  }

  /** 로그인한 본인이 쓴 후기 (최신순). 다른 회원의 후기를 회원별로 찾는 데 쓰지 않는다. */
  public List<Review> getReviewListByUser(String userId) {
    return reviewMapper.getReviewListByUser(userId);
  }

  /** 회원이 구매한 동물의 상품 ID (중복 없이). */
  public List<String> getPurchasedProductIds(String userId) {
    java.util.Set<String> ids = new java.util.LinkedHashSet<>();
    for (PurchasedAnimal animal : quizService.getPurchasedAnimalList(userId)) {
      ids.add(animal.getProductId());
    }
    return new java.util.ArrayList<>(ids);
  }

  /** productId → 내가 쓴 후기. 없으면 아직 쓸 수 있는 상품. */
  public Map<String, Review> getReviewMapByUser(String userId) {
    Map<String, Review> map = new HashMap<>();
    for (Review review : reviewMapper.getReviewListByUser(userId)) {
      map.put(review.getProductId(), review);
    }
    return map;
  }

  public Double getAverageStarByProduct(String productId) {
    return reviewMapper.getAverageStarByProduct(productId);
  }

  public boolean hasPurchased(String userId, String productId) {
    for (PurchasedAnimal animal : quizService.getPurchasedAnimalList(userId)) {
      if (animal.getProductId().equals(productId)) {
        return true;
      }
    }
    return false;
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

    if (!hasPurchased(review.getUserId(), review.getProductId())) {
      throw new IllegalArgumentException("리뷰는 구매자만 작성할 수 있습니다.");
    }

    if (reviewMapper.countReviewsByUser(review.getUserId(), review.getProductId()) > 0) {
      throw new IllegalArgumentException("이미 이 상품에 리뷰를 작성했어요.");
    }

    reviewMapper.insertReview(review);
  }

  /** What the "write a review" area of a product page shows. */
  public enum WriteState {
    /** Not signed in. */
    GUEST,
    /** Signed in but has not bought this product. */
    NOT_PURCHASED,
    /** Bought it and already wrote a review. */
    ALREADY_REVIEWED,
    /** Bought it and can write a review. */
    CAN_WRITE
  }

  /**
   * Same rules as {@link #addReview}: only buyers, one review per product.
   *
   * @param userId
   *          the signed-in user, or null for a guest
   */
  public WriteState getWriteState(String userId, String productId) {
    if (userId == null) {
      return WriteState.GUEST;
    }
    if (!hasPurchased(userId, productId)) {
      return WriteState.NOT_PURCHASED;
    }
    return reviewMapper.countReviewsByUser(userId, productId) > 0 ? WriteState.ALREADY_REVIEWED : WriteState.CAN_WRITE;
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
