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

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import javax.servlet.http.HttpSession;

import org.mybatis.jpetstore.domain.Order;
import org.mybatis.jpetstore.service.AdminOperationsService;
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
@RequestMapping("/admin")
public class AdminOperationsController {
  /** Order status names, plus the name shown for a status the store does not know. */
  private static final Map<String, String> STATUS_LABELS = statusLabels();

  private final AdminOperationsService service;

  public AdminOperationsController(AdminOperationsService service) {
    this.service = service;
  }

  private String user(HttpSession session) {
    String username = AccountController.getSignedInUsername(session);
    if (username == null)
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "관리자로 로그인하세요.");
    return username;
  }

  private static Map<String, String> statusLabels() {
    Map<String, String> labels = new HashMap<>(Order.STATUS_LABELS);
    labels.put("UNKNOWN", "상태 확인 필요");
    return Collections.unmodifiableMap(labels);
  }

  private Map<String, Object> context(HttpSession session, Model model, Map<String, String> params, boolean orders) {
    String sort = params.getOrDefault("sort", orders ? "NEW" : "LOW");
    Map<String, Object> f = service.filter(user(session), orders, params.getOrDefault("status", "ALL"),
        params.getOrDefault("query", ""), sort, params.getOrDefault("from", ""), params.getOrDefault("to", ""));
    String productId = params.getOrDefault("productId", "");
    if (productId.length() > 10)
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "상품 번호를 확인하세요.");
    f.put("productId", productId);
    model.addAllAttributes(f);
    model.addAttribute("adminSection", orders ? "orders" : "inventory");
    model.addAttribute("adminTitle", orders ? "주문 관리" : "재고 관리");
    model.addAttribute("adminStylesheet", "admin-operations.css");
    model.addAttribute("page", page(params));
    model.addAttribute("statusLabels", STATUS_LABELS);
    AdminPageSupport.csrf(session, "adminOperationsCsrf");
    return f;
  }

  private static int page(Map<String, String> p) {
    return AdminPageSupport.pageNumber(p, "page");
  }

  @GetMapping("/orders")
  public String orders(@RequestParam Map<String, String> p, HttpSession s, Model m) {
    return list(p, s, m, true);
  }

  @GetMapping("/inventory")
  public String inventory(@RequestParam Map<String, String> p, HttpSession s, Model m) {
    return list(p, s, m, false);
  }

  private String list(Map<String, String> p, HttpSession s, Model m, boolean orders) {
    Map<String, Object> f = context(s, m, p, orders);
    int count = service.count(orders, f), current = AdminPageSupport.paginate(m, page(p), count);
    m.addAttribute("page", current);
    m.addAttribute("totalCount", count);
    m.addAttribute("rows", service.list(orders, f, current));
    if (orders)
      m.addAttribute("orderSummary", service.orderSummary(f));
    m.addAttribute("isOrders", orders);
    return "admin/OperationsList";
  }

  @GetMapping("/orders/{id}")
  public String order(@PathVariable("id") int id, @RequestParam Map<String, String> p, HttpSession s, Model m) {
    context(s, m, p, true);
    m.addAttribute("order", service.order(user(s), id));
    m.addAttribute("lines", service.lines(user(s), id));
    m.addAttribute("history", service.orderHistory(user(s), id));
    m.addAttribute("isOrders", true);
    return "admin/OperationDetail";
  }

  @GetMapping("/inventory/{id}")
  public String stock(@PathVariable("id") String id, @RequestParam Map<String, String> p, HttpSession s, Model m) {
    context(s, m, p, false);
    m.addAttribute("stock", service.stock(user(s), id));
    m.addAttribute("history", service.stockHistory(user(s), id));
    m.addAttribute("isOrders", false);
    return "admin/OperationDetail";
  }

  @PostMapping("/orders/{id}")
  public String updateOrder(@PathVariable("id") int id, @RequestParam Map<String, String> p, HttpSession s,
      RedirectAttributes r) {
    csrf(s, p);
    return update(p, s, r, true, Integer.toString(id));
  }

  @PostMapping("/inventory/{id}")
  public String updateStock(@PathVariable("id") String id, @RequestParam Map<String, String> p, HttpSession s,
      RedirectAttributes r) {
    csrf(s, p);
    return update(p, s, r, false, id);
  }

  private void csrf(HttpSession s, Map<String, String> p) {
    user(s);
    if (p.get("csrf") == null || !p.get("csrf").equals(s.getAttribute("adminOperationsCsrf")))
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "요청을 다시 시도하세요.");
  }

  private String update(Map<String, String> p, HttpSession s, RedirectAttributes r, boolean orders, String id) {
    // Validate return context before mutating data.
    service.filter(user(s), orders, p.getOrDefault("status", "ALL"), p.getOrDefault("query", ""),
        p.getOrDefault("sort", orders ? "NEW" : "LOW"), p.getOrDefault("from", ""), p.getOrDefault("to", ""));
    page(p);
    try {
      if (orders)
        service.changeOrder(user(s), Integer.parseInt(id), p.getOrDefault("expected", ""), p.getOrDefault("next", ""),
            p.get("reason"));
      else
        service.changeStock(user(s), id, Long.parseLong(p.getOrDefault("version", "")),
            Integer.parseInt(p.getOrDefault("qty", "")), p.get("reason"));
      r.addFlashAttribute("operationMessage", orders ? "주문 상태를 변경했습니다." : "재고 수량을 변경했습니다.");
    } catch (NumberFormatException ex) {
      preserve(r, p, "수량을 정수로 입력하고 다시 시도하세요.");
    } catch (ResponseStatusException ex) {
      if (ex.getStatus() != HttpStatus.BAD_REQUEST && ex.getStatus() != HttpStatus.CONFLICT)
        throw ex;
      preserve(r, p, ex.getReason());
    } catch (DataAccessException ex) {
      preserve(r, p, "저장하지 못했습니다. 입력 내용을 확인하고 다시 시도하세요.");
    }
    for (String key : new String[] { "status", "query", "sort", "from", "to", "page", "productId" })
      if (p.containsKey(key))
        r.addAttribute(key, p.get(key));
    return "redirect:/admin/" + (orders ? "orders/" : "inventory/") + id;
  }

  private void preserve(RedirectAttributes r, Map<String, String> p, String message) {
    r.addFlashAttribute("operationError", message);
    r.addFlashAttribute("inputReason", p.get("reason"));
    r.addFlashAttribute("inputQty", p.get("qty"));
  }
}
