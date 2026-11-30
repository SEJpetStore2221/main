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

import java.util.UUID;

import javax.servlet.http.HttpSession;

import org.mybatis.jpetstore.service.AdminQuizService;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin/quizzes")
public class AdminQuizController {
  private final AdminQuizService service;

  public AdminQuizController(AdminQuizService service) {
    this.service = service;
  }

  private String username(HttpSession session) {
    Object value = session.getAttribute("accountBean");
    if (!(value instanceof AccountController.AccountSession))
      return null;
    AccountController.AccountSession account = (AccountController.AccountSession) value;
    return account.isAuthenticated() ? account.getAccount().getUsername() : null;
  }

  @GetMapping
  public String list(@RequestParam(value = "status", defaultValue = "PENDING") String status,
      @RequestParam(value = "page", defaultValue = "1") int page,
      @RequestParam(value = "sort", defaultValue = "ID_ASC") String sort,
      @RequestParam(value = "query", defaultValue = "") String query, HttpSession session, Model model) {
    String user = username(session);
    if (user == null)
      return "redirect:/account";
    service.requireAdmin(user);
    service.validateStatus(status);
    service.validateSort(sort);
    if (page < 1)
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
    query = service.normalizeQuery(query);
    int total = service.count(status, query);
    int pages = Math.max(1, (total + 19) / 20);
    page = Math.min(page, pages);
    model.addAttribute("totalPages", pages);
    model.addAttribute("rangeStart", total == 0 ? 0 : (page - 1) * 20 + 1);
    model.addAttribute("rangeEnd", Math.min(page * 20, total));
    model.addAttribute("query", query);
    model.addAttribute("quizzes", service.list(user, status, page, sort, query));
    if (session.getAttribute("adminQuizCsrf") == null)
      session.setAttribute("adminQuizCsrf", UUID.randomUUID().toString());
    model.addAttribute("adminSection", "quizzes");
    model.addAttribute("adminTitle", "후기 기반 AI 퀴즈 검수");
    model.addAttribute("adminStylesheet", "admin-reviews.css");
    model.addAttribute("sort", sort);
    model.addAttribute("status", status);
    model.addAttribute("page", page);
    model.addAttribute("pendingCount", service.count("PENDING", query));
    model.addAttribute("approvedCount", service.count("APPROVED", query));
    model.addAttribute("rejectedCount", service.count("REJECTED", query));
    model.addAttribute("totalCount", total);
    return "admin/Quizzes";
  }

  @GetMapping("/{candidateId}")
  public String detail(@PathVariable("candidateId") int candidateId,
      @RequestParam(value = "status", defaultValue = "PENDING") String status,
      @RequestParam(value = "sort", defaultValue = "ID_ASC") String sort,
      @RequestParam(value = "query", defaultValue = "") String query,
      @RequestParam(value = "page", defaultValue = "1") int page, HttpSession session, Model model) {
    String user = username(session);
    if (user == null)
      return "redirect:/account";
    service.validateStatus(status);
    service.validateSort(sort);
    if (page < 1)
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
    model.addAttribute("quiz", service.getCandidate(user, candidateId));
    model.addAttribute("sources", service.getSources(user, candidateId));
    model.addAttribute("status", status);
    model.addAttribute("sort", sort);
    model.addAttribute("query", service.normalizeQuery(query));
    model.addAttribute("page", page);
    model.addAttribute("adminSection", "quizzes");
    model.addAttribute("adminTitle", "퀴즈 검수 상세");
    model.addAttribute("adminStylesheet", "admin-reviews.css");
    if (session.getAttribute("adminQuizCsrf") == null)
      session.setAttribute("adminQuizCsrf", UUID.randomUUID().toString());
    return "admin/QuizDetail";
  }

  @PostMapping("/{candidateId}")
  public String moderate(@PathVariable("candidateId") int candidateId, @RequestParam("approved") int approved,
      @RequestParam(value = "reason", defaultValue = "") String reason, @RequestParam("csrf") String csrf,
      @RequestParam(value = "status", defaultValue = "PENDING") String status,
      @RequestParam(value = "sort", defaultValue = "ID_ASC") String sort,
      @RequestParam(value = "query", defaultValue = "") String query,
      @RequestParam(value = "page", defaultValue = "1") int page, @RequestParam("version") long version,
      HttpSession session, RedirectAttributes redirect) {
    String user = username(session);
    if (user == null)
      return "redirect:/account";
    if (!csrf.equals(session.getAttribute("adminQuizCsrf")))
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "요청을 다시 시도하세요.");
    service.validateStatus(status);
    service.validateSort(sort);
    query = service.normalizeQuery(query);
    if (page < 1)
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
    boolean detailError = false;
    try {
      boolean changed = service.moderate(user, candidateId, approved, reason, version);
      redirect.addFlashAttribute("moderationMessage",
          changed ? "퀴즈 #" + candidateId + (approved == 1 ? "을 통과 처리했습니다." : "을 반려 처리했습니다.")
              : "퀴즈 #" + candidateId + (approved == 1 ? "은 이미 통과된 퀴즈입니다." : "은 이미 반려된 퀴즈입니다."));
    } catch (ResponseStatusException ex) {
      if (ex.getStatus() != HttpStatus.BAD_REQUEST && ex.getStatus() != HttpStatus.CONFLICT
          && ex.getStatus() != HttpStatus.NOT_FOUND)
        throw ex;
      preserveError(redirect, candidateId, reason, ex.getReason());
      detailError = ex.getStatus() != HttpStatus.NOT_FOUND;
    } catch (DataAccessException ex) {
      preserveError(redirect, candidateId, reason, "저장하지 못했습니다. 잠시 후 다시 시도하세요.");
      detailError = true;
    }
    redirect.addAttribute("page", page);
    redirect.addAttribute("status", status);
    redirect.addAttribute("sort", sort);
    if (!query.isEmpty())
      redirect.addAttribute("query", query);
    return detailError ? "redirect:/admin/quizzes/" + candidateId : "redirect:/admin/quizzes";
  }

  private void preserveError(RedirectAttributes redirect, int candidateId, String reason, String message) {
    redirect.addFlashAttribute("errorCandidateId", candidateId);
    redirect.addFlashAttribute("errorReason", reason);
    redirect.addFlashAttribute("moderationError", message);
  }
}
