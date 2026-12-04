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

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import javax.servlet.http.HttpSession;

import org.mybatis.jpetstore.service.AdminCatalogService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class AdminController {
  private final AdminCatalogService service;

  public AdminController(AdminCatalogService service) {
    this.service = service;
  }

  @GetMapping({ "/admin", "/admin/", "/admin/dashboard" })
  public String index(@RequestParam Map<String, String> p, HttpSession s, Model m) {
    return report(p, s, m);
  }

  @GetMapping("/admin/sales")
  public String sales(@RequestParam Map<String, String> p, RedirectAttributes redirect) {
    for (String key : List.of("from", "to", "page", "dailyPage", "dailyOpen")) {
      if (p.containsKey(key))
        redirect.addAttribute(key, p.get(key));
    }
    return "redirect:/admin/";
  }

  private String report(Map<String, String> p, HttpSession s, Model m) {
    Object bean = s.getAttribute("accountBean");
    if (!(bean instanceof AccountController.AccountSession))
      throw new ResponseStatusException(HttpStatus.FORBIDDEN);
    AccountController.AccountSession a = (AccountController.AccountSession) bean;
    if (!a.isAuthenticated())
      throw new ResponseStatusException(HttpStatus.FORBIDDEN);
    LocalDate today = LocalDate.now(ZoneId.of("Asia/Seoul"));
    String from = p.getOrDefault("from", today.minusDays(6).toString()), to = p.getOrDefault("to", today.toString());
    Map<String, Object> f = service.period(a.getAccount().getUsername(), from, to);
    int page;
    int dailyPage;
    try {
      page = Integer.parseInt(p.getOrDefault("page", "1"));
      dailyPage = Integer.parseInt(p.getOrDefault("dailyPage", "1"));
      if (page < 1 || page > 1000000 || dailyPage < 1 || dailyPage > 1000000)
        throw new NumberFormatException();
    } catch (NumberFormatException e) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "페이지를 확인하세요.");
    }
    Map<String, Object> report = service.report(a.getAccount().getUsername(), f, page);
    m.addAllAttributes(report);
    m.addAllAttributes(f);
    List<?> daily = (List<?>) report.getOrDefault("daily", Collections.emptyList());
    List<?> newestFirst = new ArrayList<>(daily);
    Collections.reverse(newestFirst);
    int dailyPages = Math.max(1, (daily.size() + 19) / 20);
    dailyPage = Math.min(dailyPage, dailyPages);
    int start = (dailyPage - 1) * 20, end = Math.min(start + 20, daily.size());
    m.addAttribute("dailyRows", newestFirst.subList(start, end));
    m.addAttribute("dailyPage", dailyPage);
    m.addAttribute("dailyPages", dailyPages);
    m.addAttribute("dailyCount", daily.size());
    m.addAttribute("dailyStart", daily.isEmpty() ? 0 : start + 1);
    m.addAttribute("dailyEnd", end);
    m.addAttribute("dailyOpen",
        Boolean.parseBoolean(p.getOrDefault("dailyOpen", p.containsKey("dailyPage") ? "true" : "false")));
    int total = ((Number) report.get("rankingCount")).intValue();
    m.addAttribute("page", AdminPageSupport.paginate(m, page, total));
    m.addAttribute("today", today.toString());
    m.addAttribute("weekFrom", today.minusDays(6).toString());
    m.addAttribute("monthFrom", today.minusDays(29).toString());
    m.addAttribute("adminSection", "dashboard");
    m.addAttribute("adminTitle", "관리자 대시보드");
    m.addAttribute("adminStylesheet", "admin-operations.css");
    return "admin/Reports";
  }
}
