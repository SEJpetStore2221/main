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

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Collections;

import org.junit.jupiter.api.Test;
import org.mybatis.jpetstore.domain.Account;
import org.mybatis.jpetstore.service.AdminReviewService;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class AdminReviewControllerTest {
  private final AdminReviewService service = mock(AdminReviewService.class);
  private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new AdminReviewController(service)).build();

  private MockHttpSession login() {
    Account account = new Account();
    account.setUsername("admin");
    MockHttpSession session = new MockHttpSession();
    session.setAttribute("accountBean", new AccountController.AccountSession(account, Collections.emptyList(), true));
    return session;
  }

  @Test
  void anonymousRedirects() throws Exception {
    mvc.perform(get("/admin/reviews")).andExpect(redirectedUrl("/account"));
    verifyNoInteractions(service);
  }

  @Test
  void csrfRequiredAndValidSubmission() throws Exception {
    when(service.normalizeQuery(" ")).thenReturn("");
    when(service.normalizeQuery("")).thenReturn("");
    when(service.moderate("admin", 1, 1, "", 0L)).thenReturn(true);
    MockHttpSession session = login();
    session.setAttribute("adminReviewCsrf", "token");
    mvc.perform(
        post("/admin/reviews/1").session(session).param("approved", "1").param("csrf", "wrong").param("version", "0"))
        .andExpect(status().isForbidden());
    verifyNoInteractions(service);
    mvc.perform(
        post("/admin/reviews/1").session(session).param("approved", "1").param("csrf", "token").param("version", "0"))
        .andExpect(redirectedUrl("/admin/reviews?page=1&status=PENDING&sort=ID_ASC"))
        .andExpect(result -> org.assertj.core.api.Assertions.assertThat(result.getFlashMap().get("moderationMessage"))
            .isEqualTo("후기 #1을 통과 처리했습니다."));
    verify(service).moderate("admin", 1, 1, "", 0L);
  }

  @Test
  void errorsPreserveReasonAndCurrentPage() throws Exception {
    when(service.normalizeQuery("")).thenReturn("");
    when(service.moderate("admin", 1, 0, "근거 확인", 0L)).thenThrow(
        new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.CONFLICT,
            "다른 관리자가 처리했습니다."));
    MockHttpSession session = login();
    session.setAttribute("adminReviewCsrf", "token");
    mvc.perform(post("/admin/reviews/1").session(session).param("approved", "0").param("reason", "근거 확인")
        .param("csrf", "token").param("version", "0").param("page", "2"))
        .andExpect(redirectedUrl("/admin/reviews/1?page=2&status=PENDING&sort=ID_ASC")).andExpect(result -> {
          org.assertj.core.api.Assertions.assertThat(result.getFlashMap().get("errorReason")).isEqualTo("근거 확인");
          org.assertj.core.api.Assertions.assertThat(result.getFlashMap().get("errorReviewId")).isEqualTo(1);
          org.assertj.core.api.Assertions.assertThat(result.getFlashMap().get("moderationError"))
              .isEqualTo("다른 관리자가 처리했습니다.");
        });
  }

  @Test
  void clampsPageAfterLastItemIsProcessed() throws Exception {
    when(service.normalizeQuery("")).thenReturn("");
    when(service.count("PENDING", "")).thenReturn(20);
    mvc.perform(get("/admin/reviews").session(login()).param("page", "2")).andExpect(result -> {
      org.assertj.core.api.Assertions.assertThat(result.getModelAndView().getModel().get("page")).isEqualTo(1);
      org.assertj.core.api.Assertions.assertThat(result.getModelAndView().getModel().get("rangeEnd")).isEqualTo(20);
    });
    verify(service).list("admin", "PENDING", 1, "ID_ASC", "");
  }

  @Test
  void navigationChecksCurrentAdminMembership() {
    org.springframework.mock.web.MockHttpServletRequest request = new org.springframework.mock.web.MockHttpServletRequest();
    org.mybatis.jpetstore.service.AdminAccessService access = mock(
        org.mybatis.jpetstore.service.AdminAccessService.class);
    AdminNavigationAdvice advice = new AdminNavigationAdvice(access);
    org.assertj.core.api.Assertions.assertThat(advice.adminAccess(request)).isFalse();
    verifyNoInteractions(service);
    request.setSession(login());
    when(access.isAdmin("admin")).thenReturn(true, false);
    org.assertj.core.api.Assertions.assertThat(advice.adminAccess(request)).isTrue();
    org.assertj.core.api.Assertions.assertThat(advice.adminAccess(request)).isFalse();
  }

  @Test
  void detailViewPreservesListContext() throws Exception {
    org.mybatis.jpetstore.domain.ModeratedReview review = new org.mybatis.jpetstore.domain.ModeratedReview();
    review.setReviewId(1);
    when(service.getReview("admin", 1)).thenReturn(review);
    when(service.normalizeQuery("Bulldog")).thenReturn("Bulldog");
    mvc.perform(get("/admin/reviews/1").session(login()).param("status", "APPROVED").param("page", "2")
        .param("sort", "ID_ASC").param("query", "Bulldog")).andExpect(result -> {
          org.assertj.core.api.Assertions.assertThat(result.getModelAndView().getViewName())
              .isEqualTo("admin/ReviewDetail");
          org.assertj.core.api.Assertions.assertThat(result.getModelAndView().getModel().get("review"))
              .isSameAs(review);
          org.assertj.core.api.Assertions.assertThat(result.getModelAndView().getModel().get("page")).isEqualTo(2);
          org.assertj.core.api.Assertions.assertThat(result.getModelAndView().getModel().get("query"))
              .isEqualTo("Bulldog");
        });
  }
}
