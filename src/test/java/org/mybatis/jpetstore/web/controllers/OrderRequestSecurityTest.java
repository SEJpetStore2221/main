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

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.mybatis.jpetstore.domain.Account;
import org.mybatis.jpetstore.service.OrderService;
import org.mybatis.jpetstore.web.configuration.OrderRequestInterceptor;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class OrderRequestSecurityTest {
  @Test
  void checkoutPostRequiresAuthenticatedSessionAndMatchingToken() throws Exception {
    OrderService service = mock(OrderService.class);
    OrderController controller = new OrderController();
    ReflectionTestUtils.setField(controller, "orderService", service);
    MockMvc mvc = MockMvcBuilders.standaloneSetup(controller)
        .addMappedInterceptors(new String[] { "/order/**" }, new OrderRequestInterceptor()).build();
    mvc.perform(post("/order/new").param("confirmed", "true")).andExpect(redirectedUrl("/account"));
    MockHttpSession session = new MockHttpSession();
    Account account = new Account();
    account.setUsername("j2ee");
    session.setAttribute("accountBean", new AccountController.AccountSession(account, List.of(), true));
    mvc.perform(post("/order/new").session(session).param("confirmed", "true")).andExpect(status().isForbidden());
    mvc.perform(post("/order/new/").session(session)).andExpect(status().isForbidden());
    session.setAttribute("orderCsrf", "token");
    mvc.perform(post("/order/new").session(session).param("csrf", "wrong")).andExpect(status().isForbidden());
    mvc.perform(post("/order/new").session(session).param("csrf", "token"))
        .andExpect(result -> org.assertj.core.api.Assertions.assertThat(result.getModelAndView().getViewName())
            .isEqualTo("order/ConfirmOrder"));
    verifyNoInteractions(service);
  }
}
