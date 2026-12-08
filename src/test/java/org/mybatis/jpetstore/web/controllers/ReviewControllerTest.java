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
package org.mybatis.jpetstore.web.controllers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mybatis.jpetstore.domain.Account;
import org.mybatis.jpetstore.domain.Review;
import org.mybatis.jpetstore.service.ReviewService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.ui.Model;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class ReviewControllerTest {

  @Mock
  private ReviewService reviewService;

  @InjectMocks
  private ReviewController reviewController;

  @Test
  void addReviewRedirectsToProductPage() {
    String view = reviewController.addReview("FI-SW-01", 5, "좋아요", "tok", signedIn("j2ee"), new ExtendedModelMap());

    assertThat(view).isEqualTo("redirect:/catalog/viewProduct?productId=FI-SW-01");
    verify(reviewService).addReview(any(Review.class));
  }

  @Test
  void addReviewRequiresSignOn() {
    String view = reviewController.addReview("FI-SW-01", 5, "좋아요", "tok", new MockHttpSession(),
        new ExtendedModelMap());

    assertThat(view).isEqualTo("redirect:/account");
    verify(reviewService, never()).addReview(any());
  }

  @Test
  void addReviewShowsServiceMessageOnError() {
    doThrow(new IllegalArgumentException("리뷰는 구매자만 작성할 수 있습니다.")).when(reviewService).addReview(any());
    Model model = new ExtendedModelMap();

    String view = reviewController.addReview("FI-SW-01", 5, "좋아요", "tok", signedIn("j2ee"), model);

    assertThat(view).isEqualTo("common/Error");
    assertThat(model.asMap().get("message")).isEqualTo("리뷰는 구매자만 작성할 수 있습니다.");
  }

  @Test
  void addReviewShowsErrorPageInsteadOf500OnDatabaseError() {
    doThrow(new DataIntegrityViolationException("fk_review_1")).when(reviewService).addReview(any());
    Model model = new ExtendedModelMap();

    String view = reviewController.addReview("NOPE", 5, "없는 상품", "tok", signedIn("j2ee"), model);

    assertThat(view).isEqualTo("common/Error");
    assertThat((String) model.asMap().get("message")).doesNotContain("fk_review_1");
  }

  @Test
  void addReviewShowsErrorPageWhenDuplicateSlipsThrough() {
    doThrow(new DuplicateKeyException("uk_review_product_user")).when(reviewService).addReview(any());

    String view = reviewController.addReview("FI-SW-01", 5, "연타", "tok", signedIn("j2ee"), new ExtendedModelMap());

    assertThat(view).isEqualTo("common/Error");
  }

  @Test
  void addAndDeleteRejectWrongCsrfToken() {
    assertThatThrownBy(
        () -> reviewController.addReview("FI-SW-01", 5, "좋아요", "bad", signedIn("j2ee"), new ExtendedModelMap()))
            .isInstanceOf(ResponseStatusException.class);
    assertThatThrownBy(() -> reviewController.deleteReview(1, "FI-SW-01", "", signedIn("j2ee"), new ExtendedModelMap()))
        .isInstanceOf(ResponseStatusException.class);
    verify(reviewService, never()).addReview(any());
    verify(reviewService, never()).deleteReview(anyInt(), any());
  }

  private MockHttpSession signedIn(String username) {
    Account account = new Account();
    account.setUsername(username);
    MockHttpSession session = new MockHttpSession();
    session.setAttribute("accountBean", new AccountController.AccountSession(account, List.of(), true));
    session.setAttribute("reviewCsrf", "tok");
    return session;
  }

}
