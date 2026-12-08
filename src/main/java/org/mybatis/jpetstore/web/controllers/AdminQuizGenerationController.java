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

import org.mybatis.jpetstore.service.AdminQuizService;
import org.mybatis.jpetstore.service.ReviewQuizGenerationService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * The "make AI quizzes from reviews" button on the admin quiz page. New candidates appear in the pending tab.
 */
@Controller
@RequestMapping("/admin/quizzes")
public class AdminQuizGenerationController {

  private final AdminQuizService adminQuizService;
  private final ReviewQuizGenerationService generationService;

  public AdminQuizGenerationController(AdminQuizService adminQuizService,
      ReviewQuizGenerationService generationService) {
    this.adminQuizService = adminQuizService;
    this.generationService = generationService;
  }

  @PostMapping("/generate")
  public String generate(@RequestParam("csrf") String csrf, HttpSession session, RedirectAttributes redirect) {
    String user = username(session);
    if (user == null) {
      return "redirect:/account";
    }
    if (!csrf.equals(session.getAttribute("adminQuizCsrf"))) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "요청을 다시 시도하세요.");
    }
    adminQuizService.requireAdmin(user);

    if (!generationService.isAvailable()) {
      redirect.addFlashAttribute("moderationMessage", "ANTHROPIC_API_KEY가 설정되지 않아 AI퀴즈를 만들 수 없습니다.");
    } else {
      try {
        int created = generationService.generate();
        redirect.addFlashAttribute("moderationMessage",
            created == 0 ? "새로 만든 AI 퀴즈 후보가 없습니다. 승인되고 아직 사용하지 않은 후기가 3개 이상인 동물이 없거나, 생성에 실패했습니다."
                : "후기로 AI 퀴즈 후보 " + created + "개를 만들었습니다. 검수해주세요.");
      } catch (IllegalStateException e) {
        redirect.addFlashAttribute("moderationMessage", e.getMessage());
      }
    }
    return "redirect:/admin/quizzes";
  }

  private String username(HttpSession session) {
    Object value = session.getAttribute("accountBean");
    if (!(value instanceof AccountController.AccountSession)) {
      return null;
    }
    AccountController.AccountSession account = (AccountController.AccountSession) value;
    return account.isAuthenticated() ? account.getAccount().getUsername() : null;
  }
}
