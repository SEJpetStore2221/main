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

import java.util.List;

import org.junit.jupiter.api.Test;
import org.mybatis.jpetstore.domain.Account;
import org.mybatis.jpetstore.service.*;
import org.mybatis.jpetstore.web.configuration.AdminAccessInterceptor;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

class AdminSecurityBoundaryTest {
  private final AdminAccessService access = mock(AdminAccessService.class);
  private final AdminCatalogService catalog = mock(AdminCatalogService.class);
  private final AdminOperationsService operations = mock(AdminOperationsService.class);
  private final AdminReviewService reviews = mock(AdminReviewService.class);
  private final AdminQuizService quizzes = mock(AdminQuizService.class);
  private final MockMvc mvc = MockMvcBuilders
      .standaloneSetup(new AdminController(catalog), new AdminCatalogController(catalog),
          new AdminOperationsController(operations), new AdminReviewController(reviews),
          new AdminQuizController(quizzes))
      .addMappedInterceptors(new String[] { "/admin", "/admin/**" }, new AdminAccessInterceptor(access)).build();

  @Test
  void memberCannotReadOrMutateAdminResourcesEvenWithForgedTokens() throws Exception {
    MockHttpSession session = new MockHttpSession();
    Account account = new Account();
    account.setUsername("member");
    session.setAttribute("accountBean", new AccountController.AccountSession(account, List.of(), true));
    for (String key : List.of("adminReviewCsrf", "adminQuizCsrf", "adminOperationsCsrf", "adminCatalogCsrf"))
      session.setAttribute(key, "forged");
    doThrow(new ResponseStatusException(HttpStatus.FORBIDDEN)).when(access).requireAdmin("member");
    for (String path : List.of("/admin/", "/admin/sales", "/admin/orders", "/admin/orders/1", "/admin/inventory",
        "/admin/inventory/EST-1", "/admin/products", "/admin/products/FI-SW-01", "/admin/reviews", "/admin/reviews/1",
        "/admin/quizzes", "/admin/quizzes/1"))
      mvc.perform(get(path).session(session)).andExpect(status().isForbidden());
    for (String path : List.of("/admin/orders/1", "/admin/inventory/EST-1", "/admin/products",
        "/admin/products/FI-SW-01", "/admin/reviews/1", "/admin/quizzes/1"))
      mvc.perform(post(path).session(session).param("csrf", "forged").param("approved", "1").param("version", "0"))
          .andExpect(status().isForbidden());
    verifyNoInteractions(catalog, operations, reviews, quizzes);
  }

  @Test
  void anonymousMutationDoesNotReachServices() throws Exception {
    for (String path : List.of("/admin/orders/1", "/admin/inventory/EST-1", "/admin/products", "/admin/reviews/1",
        "/admin/quizzes/1"))
      mvc.perform(post(path).param("csrf", "forged")).andExpect(redirectedUrl("/account"));
    verifyNoInteractions(access, catalog, operations, reviews, quizzes);
  }
}
