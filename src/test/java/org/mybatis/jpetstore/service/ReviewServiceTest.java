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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mybatis.jpetstore.domain.PurchasedAnimal;
import org.mybatis.jpetstore.domain.Review;
import org.mybatis.jpetstore.mapper.ReviewMapper;

@ExtendWith(MockitoExtension.class)
class ReviewServiceTest {

  @Mock
  private ReviewMapper reviewMapper;

  @Mock
  private QuizService quizService;

  @InjectMocks
  private ReviewService reviewService;

  @Test
  void addReview() {
    purchased("j2ee", "FI-SW-01");
    Review review = review("j2ee", 5, "건강하게 잘 자라요.");

    reviewService.addReview(review);

    verify(reviewMapper).insertReview(review);
  }

  @Test
  void addReviewRejectsUserWhoDidNotBuy() {
    purchased("j2ee", "K9-BD-01");

    assertThatThrownBy(() -> reviewService.addReview(review("j2ee", 5, "안 샀지만 씀")))
        .isInstanceOf(IllegalArgumentException.class);

    verify(reviewMapper, never()).insertReview(any());
  }

  @Test
  void addReviewRejectsSecondReviewOnSameProduct() {
    purchased("j2ee", "FI-SW-01");
    when(reviewMapper.countReviewsByUser("j2ee", "FI-SW-01")).thenReturn(1);

    assertThatThrownBy(() -> reviewService.addReview(review("j2ee", 5, "두 번째 리뷰")))
        .isInstanceOf(IllegalArgumentException.class);

    verify(reviewMapper, never()).insertReview(any());
  }

  @Test
  void writeStateIsGuestWithoutCheckingAnything() {
    assertThat(reviewService.getWriteState(null, "FI-SW-01")).isEqualTo(ReviewService.WriteState.GUEST);

    verifyNoInteractions(quizService, reviewMapper);
  }

  @Test
  void writeStateIsNotPurchasedForUserWhoDidNotBuy() {
    purchased("j2ee", "K9-BD-01");

    assertThat(reviewService.getWriteState("j2ee", "FI-SW-01")).isEqualTo(ReviewService.WriteState.NOT_PURCHASED);
    verify(reviewMapper, never()).countReviewsByUser(anyString(), eq("FI-SW-01"));
  }

  @Test
  void writeStateSeparatesBuyersWhoAlreadyReviewed() {
    purchased("j2ee", "FI-SW-01");
    when(reviewMapper.countReviewsByUser("j2ee", "FI-SW-01")).thenReturn(0, 1);

    assertThat(reviewService.getWriteState("j2ee", "FI-SW-01")).isEqualTo(ReviewService.WriteState.CAN_WRITE);
    assertThat(reviewService.getWriteState("j2ee", "FI-SW-01")).isEqualTo(ReviewService.WriteState.ALREADY_REVIEWED);
  }

  @Test
  void addReviewRejectsStarOutOfRange() {
    assertThatThrownBy(() -> reviewService.addReview(review("j2ee", 0, "별점 0점")))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> reviewService.addReview(review("j2ee", 6, "별점 6점")))
        .isInstanceOf(IllegalArgumentException.class);

    verify(reviewMapper, never()).insertReview(any());
  }

  @Test
  void addReviewRejectsBlankContent() {
    assertThatThrownBy(() -> reviewService.addReview(review("j2ee", 3, null)))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> reviewService.addReview(review("j2ee", 3, "")))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> reviewService.addReview(review("j2ee", 3, "   ")))
        .isInstanceOf(IllegalArgumentException.class);

    verify(reviewMapper, never()).insertReview(any());
  }

  @Test
  void addReviewRejectsTooLongContent() {
    assertThatThrownBy(() -> reviewService.addReview(review("j2ee", 3, "가".repeat(256))))
        .isInstanceOf(IllegalArgumentException.class);

    verify(reviewMapper, never()).insertReview(any());
  }

  @Test
  void deleteOwnReview() {
    when(reviewMapper.getReview(1)).thenReturn(review("j2ee", 5, "내 리뷰"));

    reviewService.deleteReview(1, "j2ee");

    verify(reviewMapper).deleteReview(1);
  }

  @Test
  void deleteReviewRejectsOtherUser() {
    when(reviewMapper.getReview(1)).thenReturn(review("j2ee", 5, "j2ee의 리뷰"));

    assertThatThrownBy(() -> reviewService.deleteReview(1, "ACID")).isInstanceOf(IllegalArgumentException.class);

    verify(reviewMapper, never()).deleteReview(anyInt());
  }

  @Test
  void deleteReviewRejectsMissingReview() {
    when(reviewMapper.getReview(999)).thenReturn(null);

    assertThatThrownBy(() -> reviewService.deleteReview(999, "j2ee")).isInstanceOf(IllegalArgumentException.class);

    verify(reviewMapper, never()).deleteReview(anyInt());
  }

  private Review review(String userId, int star, String content) {
    Review review = new Review();
    review.setProductId("FI-SW-01");
    review.setUserId(userId);
    review.setStar(star);
    review.setContent(content);
    return review;
  }

  /** The user's purchased-animal list contains only the given product. */
  private void purchased(String userId, String productId) {
    PurchasedAnimal animal = new PurchasedAnimal();
    animal.setProductId(productId);
    when(quizService.getPurchasedAnimalList(userId)).thenReturn(List.of(animal));
  }

}