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

import org.mybatis.jpetstore.service.AdminReviewService;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin/reviews")
public class AdminReviewController {
  /** Session attribute holding the review page form token. */
  private static final String REVIEW_CSRF = "adminReviewCsrf";

  private final AdminReviewService service;

  public AdminReviewController(AdminReviewService service) {
    this.service = service;
  }

  private String username(HttpSession session) {
    return AccountController.getSignedInUsername(session);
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
    AdminPageSupport.requirePage(page);
    query = service.normalizeQuery(query);
    int total = service.count(status, query);
    page = AdminPageSupport.paginate(model, page, total);
    model.addAttribute("query", query);
    model.addAttribute("reviews", service.list(user, status, page, sort, query));
    AdminPageSupport.csrf(session, REVIEW_CSRF);
    model.addAttribute("adminSection", "reviews");
    model.addAttribute("adminTitle", "후기 검수");
    model.addAttribute("adminStylesheet", "admin-reviews.css");
    model.addAttribute("sort", sort);
    model.addAttribute("status", status);
    model.addAttribute("page", page);
    model.addAttribute("pendingCount", service.count("PENDING", query));
    model.addAttribute("approvedCount", service.count("APPROVED", query));
    model.addAttribute("rejectedCount", service.count("REJECTED", query));
    model.addAttribute("totalCount", total);
    return "admin/Reviews";
  }

  @GetMapping("/{reviewId}")
  public String detail(@PathVariable("reviewId") int reviewId,
      @RequestParam(value = "status", defaultValue = "PENDING") String status,
      @RequestParam(value = "sort", defaultValue = "ID_ASC") String sort,
      @RequestParam(value = "query", defaultValue = "") String query,
      @RequestParam(value = "page", defaultValue = "1") int page, HttpSession session, Model model) {
    String user = username(session);
    if (user == null)
      return "redirect:/account";
    service.validateStatus(status);
    service.validateSort(sort);
    AdminPageSupport.requirePage(page);
    model.addAttribute("review", service.getReview(user, reviewId));
    model.addAttribute("status", status);
    model.addAttribute("sort", sort);
    model.addAttribute("query", service.normalizeQuery(query));
    model.addAttribute("page", page);
    model.addAttribute("adminSection", "reviews");
    model.addAttribute("adminTitle", "후기 검수 상세");
    model.addAttribute("adminStylesheet", "admin-reviews.css");
    AdminPageSupport.csrf(session, REVIEW_CSRF);
    return "admin/ReviewDetail";
  }

  @PostMapping("/{reviewId}")
  public String moderate(@PathVariable("reviewId") int reviewId, @RequestParam("approved") int approved,
      @RequestParam(value = "reason", defaultValue = "") String reason, @RequestParam("csrf") String csrf,
      @RequestParam(value = "status", defaultValue = "PENDING") String status,
      @RequestParam(value = "sort", defaultValue = "ID_ASC") String sort,
      @RequestParam(value = "query", defaultValue = "") String query,
      @RequestParam(value = "page", defaultValue = "1") int page, @RequestParam("version") long version,
      HttpSession session, RedirectAttributes redirect) {
    String user = username(session);
    if (user == null)
      return "redirect:/account";
    if (!csrf.equals(session.getAttribute(REVIEW_CSRF)))
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "요청을 다시 시도하세요.");
    service.validateStatus(status);
    service.validateSort(sort);
    query = service.normalizeQuery(query);
    AdminPageSupport.requirePage(page);
    boolean detailError = false;
    try {
      boolean changed = service.moderate(user, reviewId, approved, reason, version);
      redirect.addFlashAttribute("moderationMessage",
          changed ? "후기 #" + reviewId + (approved == 1 ? "을 통과 처리했습니다." : "을 반려 처리했습니다.")
              : "후기 #" + reviewId + (approved == 1 ? "은 이미 통과된 후기입니다." : "은 이미 반려된 후기입니다."));
    } catch (ResponseStatusException ex) {
      if (ex.getStatus() != HttpStatus.BAD_REQUEST && ex.getStatus() != HttpStatus.CONFLICT
          && ex.getStatus() != HttpStatus.NOT_FOUND)
        throw ex;
      preserveError(redirect, reviewId, reason, ex.getReason());
      detailError = ex.getStatus() != HttpStatus.NOT_FOUND;
    } catch (DataAccessException ex) {
      preserveError(redirect, reviewId, reason, "저장하지 못했습니다. 잠시 후 다시 시도하세요.");
      detailError = true;
    }
    redirect.addAttribute("page", page);
    redirect.addAttribute("status", status);
    redirect.addAttribute("sort", sort);
    if (!query.isEmpty())
      redirect.addAttribute("query", query);
    return detailError ? "redirect:/admin/reviews/" + reviewId : "redirect:/admin/reviews";
  }

  private void preserveError(RedirectAttributes redirect, int reviewId, String reason, String message) {
    redirect.addFlashAttribute("errorReviewId", reviewId);
    redirect.addFlashAttribute("errorReason", reason);
    redirect.addFlashAttribute("moderationError", message);
  }
}
