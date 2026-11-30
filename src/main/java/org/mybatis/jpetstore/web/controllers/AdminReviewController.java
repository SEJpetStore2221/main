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

import org.mybatis.jpetstore.service.AdminReviewService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@Controller
@RequestMapping("/admin/reviews")
public class AdminReviewController {
  private final AdminReviewService service;

  public AdminReviewController(AdminReviewService service) {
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
      @RequestParam(value = "page", defaultValue = "1") int page, HttpSession session, Model model) {
    String user = username(session);
    if (user == null)
      return "redirect:/account";
    model.addAttribute("reviews", service.list(user, status, page));
    if (session.getAttribute("adminReviewCsrf") == null)
      session.setAttribute("adminReviewCsrf", UUID.randomUUID().toString());
    model.addAttribute("status", status);
    model.addAttribute("page", page);
    model.addAttribute("pendingCount", service.count("PENDING"));
    model.addAttribute("approvedCount", service.count("APPROVED"));
    model.addAttribute("rejectedCount", service.count("REJECTED"));
    model.addAttribute("totalCount", service.count(status));
    return "admin/Reviews";
  }

  @PostMapping("/{reviewId}")
  public String moderate(@PathVariable("reviewId") int reviewId, @RequestParam("approved") int approved,
      @RequestParam(value = "reason", defaultValue = "") String reason, @RequestParam("csrf") String csrf,
      @RequestParam(value = "status", defaultValue = "PENDING") String status, HttpSession session) {
    String user = username(session);
    if (user == null)
      return "redirect:/account";
    if (!csrf.equals(session.getAttribute("adminReviewCsrf")))
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "요청을 다시 시도하세요.");
    service.validateStatus(status);
    service.moderate(user, reviewId, approved, reason);
    return "redirect:/admin/reviews?status=" + status;
  }
}
