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
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.mybatis.jpetstore.domain.Account;
import org.mybatis.jpetstore.service.AdminQuizService;
import org.mybatis.jpetstore.service.ReviewQuizGenerationService;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

class AdminQuizGenerationControllerTest {

  private final AdminQuizService adminQuizService = mock(AdminQuizService.class);
  private final ReviewQuizGenerationService generationService = mock(ReviewQuizGenerationService.class);
  private final MockMvc mvc = MockMvcBuilders
      .standaloneSetup(new AdminQuizGenerationController(adminQuizService, generationService)).build();

  @Test
  void anonymousIsSentToSignOn() throws Exception {
    mvc.perform(post("/admin/quizzes/generate").param("csrf", "token")).andExpect(redirectedUrl("/account"));

    verifyNoInteractions(adminQuizService, generationService);
  }

  @Test
  void wrongCsrfTokenIsForbidden() throws Exception {
    mvc.perform(post("/admin/quizzes/generate").session(signedIn("token")).param("csrf", "wrong"))
        .andExpect(status().isForbidden());

    verifyNoInteractions(generationService);
  }

  @Test
  void nonAdminIsForbidden() throws Exception {
    doThrow(new ResponseStatusException(HttpStatus.FORBIDDEN, "관리자만 접근할 수 있습니다.")).when(adminQuizService)
        .requireAdmin("admin");

    mvc.perform(post("/admin/quizzes/generate").session(signedIn("token")).param("csrf", "token"))
        .andExpect(status().isForbidden());

    verify(generationService, never()).generate();
  }

  @Test
  void generatesAndReportsHowManyCandidatesWereMade() throws Exception {
    when(generationService.isAvailable()).thenReturn(true);
    when(generationService.generate()).thenReturn(2);

    MvcResult result = mvc.perform(post("/admin/quizzes/generate").session(signedIn("token")).param("csrf", "token"))
        .andExpect(redirectedUrl("/admin/quizzes")).andReturn();

    assertThat(result.getFlashMap().get("moderationMessage")).isEqualTo("후기로 AI 퀴즈 후보 2개를 만들었습니다. 검수해 주세요.");
  }

  @Test
  void reportsWhenNothingWasMade() throws Exception {
    when(generationService.isAvailable()).thenReturn(true);
    when(generationService.generate()).thenReturn(0);

    MvcResult result = mvc.perform(post("/admin/quizzes/generate").session(signedIn("token")).param("csrf", "token"))
        .andExpect(redirectedUrl("/admin/quizzes")).andReturn();

    assertThat((String) result.getFlashMap().get("moderationMessage")).startsWith("새로 만든 AI 퀴즈 후보가 없습니다.");
  }

  @Test
  void explainsMissingApiKeyWithoutCallingClaude() throws Exception {
    when(generationService.isAvailable()).thenReturn(false);

    MvcResult result = mvc.perform(post("/admin/quizzes/generate").session(signedIn("token")).param("csrf", "token"))
        .andExpect(redirectedUrl("/admin/quizzes")).andReturn();

    assertThat((String) result.getFlashMap().get("moderationMessage")).contains("ANTHROPIC_API_KEY");
    verify(generationService, never()).generate();
  }

  private static MockHttpSession signedIn(String csrfToken) {
    Account account = new Account();
    account.setUsername("admin");
    MockHttpSession session = new MockHttpSession();
    session.setAttribute("accountBean", new AccountController.AccountSession(account, List.of(), true));
    session.setAttribute("adminQuizCsrf", csrfToken);
    return session;
  }

}