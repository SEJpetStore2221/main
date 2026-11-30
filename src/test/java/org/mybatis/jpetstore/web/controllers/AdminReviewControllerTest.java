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
    MockHttpSession session = login();
    session.setAttribute("adminReviewCsrf", "token");
    mvc.perform(post("/admin/reviews/1").session(session).param("approved", "1").param("csrf", "wrong"))
        .andExpect(status().isForbidden());
    verifyNoInteractions(service);
    mvc.perform(post("/admin/reviews/1").session(session).param("approved", "1").param("csrf", "token"))
        .andExpect(redirectedUrl("/admin/reviews?status=PENDING"));
    verify(service).moderate("admin", 1, 1, "");
  }
}
