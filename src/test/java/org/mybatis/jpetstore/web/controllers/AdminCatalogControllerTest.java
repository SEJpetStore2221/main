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
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.mybatis.jpetstore.domain.Account;
import org.mybatis.jpetstore.service.AdminCatalogService;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

class AdminCatalogControllerTest {
  final AdminCatalogService service = mock(AdminCatalogService.class);
  final MockMvc mvc = MockMvcBuilders.standaloneSetup(new AdminCatalogController(service), new AdminController(service))
      .build();

  MockHttpSession login() {
    Account a = new Account();
    a.setUsername("j2ee");
    MockHttpSession s = new MockHttpSession();
    s.setAttribute("accountBean", new AccountController.AccountSession(a, Collections.emptyList(), true));
    s.setAttribute("adminCatalogCsrf", "token");
    return s;
  }

  @Test
  void csrfAndLoginAreRequired() throws Exception {
    mvc.perform(post("/admin/products").session(login()).param("csrf", "bad")).andExpect(status().isForbidden());
    mvc.perform(get("/admin/")).andExpect(status().isForbidden());
    mvc.perform(get("/admin/products")).andExpect(status().isForbidden());
    verify(service, never()).create(any(), any());
  }

  @Test
  void duplicatePreservesFormWithoutCreatingPartialProduct() throws Exception {
    doThrow(new org.springframework.dao.DuplicateKeyException("duplicate")).when(service).create(eq("j2ee"), any());
    mvc.perform(
        post("/admin/products").session(login()).param("csrf", "token").param("name", "테스트").param("id", "NEW-P"))
        .andExpect(redirectedUrl("/admin/products/new")).andExpect(result -> org.assertj.core.api.Assertions
            .assertThat(result.getFlashMap().get("inputForm")).isInstanceOf(Map.class));
  }

  @Test
  void conflictPreservesInputAndListFilters() throws Exception {
    doThrow(new ResponseStatusException(HttpStatus.CONFLICT, "수정 충돌")).when(service).update(eq("j2ee"), eq("FI-SW-01"),
        any());
    mvc.perform(post("/admin/products/FI-SW-01").session(login()).param("csrf", "token").param("page", "2")
        .param("filterCategory", "FISH").param("name", "수정"))
        .andExpect(redirectedUrl("/admin/products/FI-SW-01?page=2&category=FISH"))
        .andExpect(result -> org.assertj.core.api.Assertions.assertThat(result.getFlashMap().get("catalogError"))
            .isEqualTo("수정 충돌"));
  }
}
