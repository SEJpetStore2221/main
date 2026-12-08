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
import org.mybatis.jpetstore.service.AdminOperationsService;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

class AdminOperationsControllerTest {
  final AdminOperationsService service = mock(AdminOperationsService.class);
  final MockMvc mvc = MockMvcBuilders.standaloneSetup(new AdminOperationsController(service)).build();

  MockHttpSession login() {
    Account a = new Account();
    a.setUsername("j2ee");
    MockHttpSession s = new MockHttpSession();
    s.setAttribute("accountBean", new AccountController.AccountSession(a, Collections.emptyList(), true));
    s.setAttribute("adminOperationsCsrf", "token");
    return s;
  }

  @Test
  void missingOrInvalidCsrfNeverMutates() throws Exception {
    mvc.perform(post("/admin/inventory/EST-1").session(login()).param("csrf", "bad")).andExpect(status().isForbidden());
    mvc.perform(post("/admin/orders/1").session(login())).andExpect(status().isForbidden());
    mvc.perform(get("/admin/orders")).andExpect(status().isForbidden());
    verifyNoInteractions(service);
  }

  @Test
  void errorsPreserveInputAndListContext() throws Exception {
    doThrow(new ResponseStatusException(HttpStatus.CONFLICT, "재고 변경됨")).when(service).changeStock("j2ee", "EST-1", 0,
        25, "입고");
    mvc.perform(post("/admin/inventory/EST-1").session(login()).param("csrf", "token").param("version", "0")
        .param("qty", "25").param("reason", "입고").param("page", "2").param("query", "fish"))
        .andExpect(redirectedUrl("/admin/inventory/EST-1?query=fish&page=2"))
        .andExpect(result -> org.assertj.core.api.Assertions.assertThat(result.getFlashMap().get("inputReason"))
            .isEqualTo("입고"))
        .andExpect(
            result -> org.assertj.core.api.Assertions.assertThat(result.getFlashMap().get("inputQty")).isEqualTo("25"))
        .andExpect(result -> org.assertj.core.api.Assertions.assertThat(result.getFlashMap().get("operationError"))
            .isEqualTo("재고 변경됨"));
  }

  @Test
  void stateChangesUsePostAndValidCsrf() throws Exception {
    mvc.perform(post("/admin/orders/1").session(login()).param("csrf", "token").param("expected", "P")
        .param("next", "S").param("reason", "발송")).andExpect(redirectedUrl("/admin/orders/1"))
        .andExpect(result -> org.assertj.core.api.Assertions
            .assertThat((Object) result.getFlashMap().get("operationMessage")).isNotNull());
    verify(service).changeOrder("j2ee", 1, "P", "S", "발송");
  }
}
