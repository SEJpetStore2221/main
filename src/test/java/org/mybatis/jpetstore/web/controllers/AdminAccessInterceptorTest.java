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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Collections;

import org.junit.jupiter.api.Test;
import org.mybatis.jpetstore.domain.Account;
import org.mybatis.jpetstore.service.AdminAccessService;
import org.mybatis.jpetstore.web.configuration.AdminAccessInterceptor;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.server.ResponseStatusException;

class AdminAccessInterceptorTest {
  private final AdminAccessService access = mock(AdminAccessService.class);
  private final org.mybatis.jpetstore.service.AdminCatalogService catalog = mock(
      org.mybatis.jpetstore.service.AdminCatalogService.class);
  private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new AdminController(catalog), new FutureAdminController())
      .setControllerAdvice(new AdminNavigationAdvice(access))
      .addMappedInterceptors(new String[] { "/admin", "/admin/**" }, new AdminAccessInterceptor(access)).build();

  private MockHttpSession login(String username) {
    Account account = new Account();
    account.setUsername(username);
    MockHttpSession session = new MockHttpSession();
    session.setAttribute("accountBean", new AccountController.AccountSession(account, Collections.emptyList(), true));
    return session;
  }

  @Test
  void anonymousRoutesRequireLogin() throws Exception {
    mvc.perform(get("/admin")).andExpect(redirectedUrl("/account/admin"));
    mvc.perform(get("/admin/")).andExpect(redirectedUrl("/account/admin"));
    mvc.perform(get("/admin/future")).andExpect(redirectedUrl("/account/admin"));
    verifyNoInteractions(access);
  }

  @Test
  void adminEntryShowsDashboard() throws Exception {
    when(catalog.period(any(), any(), any())).thenReturn(new java.util.HashMap<>());
    when(catalog.report(any(), any(), anyInt())).thenReturn(java.util.Map.of("rankingCount", 0));
    mvc.perform(get("/admin/").session(login("admin"))).andExpect(result -> org.assertj.core.api.Assertions
        .assertThat(result.getModelAndView().getViewName()).isEqualTo("admin/Reports"));
    mvc.perform(get("/admin").session(login("admin"))).andExpect(result -> org.assertj.core.api.Assertions
        .assertThat(result.getModelAndView().getViewName()).isEqualTo("admin/Reports"));
    verify(access, times(2)).requireAdmin("admin");
  }

  @Test
  void futurePageUsesSameGuard() throws Exception {
    doThrow(new ResponseStatusException(HttpStatus.FORBIDDEN)).when(access).requireAdmin("user");
    mvc.perform(get("/admin/future").session(login("user"))).andExpect(status().isForbidden());
    mvc.perform(get("/admin/future").session(login("admin"))).andExpect(status().isOk());
  }

  @Controller
  static class FutureAdminController {
    @GetMapping("/admin/future")
    public String future() {
      return "future-page";
    }
  }
}
