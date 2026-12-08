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

import javax.servlet.http.HttpSession;

import org.mybatis.jpetstore.domain.Review;
import org.mybatis.jpetstore.service.ReviewService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

@Controller
@RequestMapping("/review")
public class ReviewController {

  private static final String ERROR_VIEW = "common/Error";

  @Autowired
  private ReviewService reviewService;

  @PostMapping("/add")
  public String addReview(@RequestParam("productId") String productId, @RequestParam("star") int star,
      @RequestParam("content") String content, @RequestParam(value = "csrf", defaultValue = "") String csrf,
      HttpSession session, Model model) {
    AccountController.AccountSession accountSession = (AccountController.AccountSession) session
        .getAttribute("accountBean");
    if (accountSession == null || !accountSession.isAuthenticated()) {
      return "redirect:/account";
    }
    checkCsrf(csrf, session);
    Review review = new Review();
    review.setProductId(productId);
    review.setStar(star);
    review.setContent(content);
    review.setUserId(accountSession.getAccount().getUsername());

    try {
      reviewService.addReview(review);
    } catch (IllegalArgumentException e) {
      model.addAttribute("message", e.getMessage());
      return ERROR_VIEW;
    } catch (DataIntegrityViolationException e) {
      model.addAttribute("message", "리뷰를 등록할 수 없습니다. 상품 정보를 확인해주세요");
      return ERROR_VIEW;
    }
    return "redirect:/catalog/viewProduct?productId=" + productId;
  }

  @PostMapping("/delete")
  public String deleteReview(@RequestParam("reviewId") int reviewId, @RequestParam("productId") String productId,
      @RequestParam(value = "csrf", defaultValue = "") String csrf, HttpSession session, Model model) {
    AccountController.AccountSession accountSession = (AccountController.AccountSession) session
        .getAttribute("accountBean");
    if (accountSession == null || !accountSession.isAuthenticated()) {
      return "redirect:/account";
    }
    checkCsrf(csrf, session);
    try {
      reviewService.deleteReview(reviewId, accountSession.getAccount().getUsername());
    } catch (IllegalArgumentException e) {
      model.addAttribute("message", e.getMessage());
      return ERROR_VIEW;
    }

    return "redirect:/catalog/viewProduct?productId=" + productId;
  }

  /** The token is put in the session when the product page is shown. */
  private static void checkCsrf(String csrf, HttpSession session) {
    if (csrf.isEmpty() || !csrf.equals(session.getAttribute("reviewCsrf"))) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "요청을 다시 시도하세요.");
    }
  }
}
