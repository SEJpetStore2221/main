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

import java.util.Map;

import javax.servlet.http.HttpSession;

import org.mybatis.jpetstore.service.AdminCatalogService;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin/products")
public class AdminCatalogController {
  private final AdminCatalogService service;

  public AdminCatalogController(AdminCatalogService service) {
    this.service = service;
  }

  private String user(HttpSession s) {
    Object b = s.getAttribute("accountBean");
    if (b instanceof AccountController.AccountSession) {
      AccountController.AccountSession a = (AccountController.AccountSession) b;
      if (a.isAuthenticated())
        return a.getAccount().getUsername();
    }
    throw new ResponseStatusException(HttpStatus.FORBIDDEN);
  }

  private void context(HttpSession s, Model m, Map<String, String> p) {
    m.addAllAttributes(service.filter(user(s), p));
    m.addAttribute("page", page(p));
    m.addAttribute("categories", service.categories(user(s)));
    m.addAttribute("adminSection", "products");
    m.addAttribute("adminTitle", "상품 관리");
    m.addAttribute("adminStylesheet", "admin-operations.css");
    AdminPageSupport.csrf(s, "adminCatalogCsrf");
  }

  private int page(Map<String, String> p) {
    try {
      int n = Integer.parseInt(p.getOrDefault("page", "1"));
      if (n < 1 || n > 1000000)
        throw new NumberFormatException();
      return n;
    } catch (NumberFormatException ex) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "페이지를 확인하세요.");
    }
  }

  @GetMapping
  public String list(@RequestParam Map<String, String> p, HttpSession s, Model m) {
    context(s, m, p);
    Map<String, Object> f = service.filter(user(s), p);
    int total = service.count(user(s), f);
    int page = AdminPageSupport.paginate(m, page(p), total);
    m.addAttribute("page", page);
    m.addAttribute("totalCount", total);
    m.addAttribute("products", service.products(user(s), f, page));
    return "admin/Products";
  }

  @GetMapping("/new")
  public String createForm(@RequestParam Map<String, String> p, HttpSession s, Model m) {
    context(s, m, p);
    m.addAttribute("newProduct", true);
    m.addAttribute("product", Map.of("active", false));
    return "admin/ProductDetail";
  }

  @GetMapping("/{id}")
  public String detail(@PathVariable("id") String id, @RequestParam Map<String, String> p, HttpSession s, Model m) {
    context(s, m, p);
    m.addAttribute("product", service.product(user(s), id));
    m.addAttribute("options", service.options(user(s), id));
    m.addAttribute("history", service.history(user(s), id));
    m.addAttribute("newProduct", false);
    return "admin/ProductDetail";
  }

  @PostMapping
  public String create(@RequestParam Map<String, String> p, HttpSession s, RedirectAttributes r) {
    validate(s, p);
    try {
      service.create(user(s), p);
      r.addFlashAttribute("catalogMessage", "상품과 첫 옵션을 등록했습니다.");
      return redirect(r, p, p.get("id"));
    } catch (ResponseStatusException e) {
      if (e.getStatus() != HttpStatus.BAD_REQUEST && e.getStatus() != HttpStatus.CONFLICT)
        throw e;
      error(r, p, "info", e.getReason());
    } catch (DuplicateKeyException e) {
      error(r, p, "info", "상품 또는 옵션 번호가 이미 사용 중입니다.");
    } catch (DataAccessException e) {
      error(r, p, "info", "저장하지 못했습니다. 입력 내용을 확인하고 다시 시도하세요.");
    }
    return redirect(r, p, "new");
  }

  @PostMapping("/{id}")
  public String save(@PathVariable("id") String id, @RequestParam Map<String, String> p, HttpSession s,
      RedirectAttributes r) {
    validate(s, p);
    try {
      service.update(user(s), id, p);
      r.addFlashAttribute("catalogMessage", "상품 정보를 저장했습니다. 설명·카테고리가 변경된 경우 판매 상태와 퀴즈 확인 안내를 확인하세요.");
    } catch (ResponseStatusException e) {
      if (e.getStatus() != HttpStatus.BAD_REQUEST && e.getStatus() != HttpStatus.CONFLICT)
        throw e;
      error(r, p, "info", e.getReason());
    } catch (DataAccessException e) {
      error(r, p, "info", "저장하지 못했습니다. 잠시 후 다시 시도하세요.");
    }
    return redirect(r, p, id);
  }

  @PostMapping({ "/{id}/options", "/{id}/options/{itemId}" })
  public String option(@PathVariable("id") String id, @PathVariable(value = "itemId", required = false) String itemId,
      @RequestParam Map<String, String> p, HttpSession s, RedirectAttributes r) {
    validate(s, p);
    String kind = itemId == null ? "newOption" : itemId;
    try {
      service.option(user(s), id, itemId, p, itemId == null);
      r.addFlashAttribute("catalogMessage", itemId == null ? "옵션을 등록했습니다." : "옵션을 수정했습니다.");
    } catch (ResponseStatusException e) {
      if (e.getStatus() != HttpStatus.BAD_REQUEST && e.getStatus() != HttpStatus.CONFLICT)
        throw e;
      error(r, p, kind, e.getReason());
    } catch (DuplicateKeyException e) {
      error(r, p, kind, "이미 사용 중인 옵션 번호입니다.");
    } catch (DataAccessException e) {
      error(r, p, kind, "저장하지 못했습니다. 입력 내용을 확인하고 다시 시도하세요.");
    }
    return redirect(r, p, id);
  }

  private void validate(HttpSession s, Map<String, String> p) {
    service.requireAdmin(user(s));
    if (p.get("csrf") == null || !p.get("csrf").equals(s.getAttribute("adminCatalogCsrf")))
      throw new ResponseStatusException(HttpStatus.FORBIDDEN);
    Map<String, String> filters = new java.util.HashMap<>(p);
    filters.put("category", p.getOrDefault("filterCategory", ""));
    service.filter(user(s), filters);
    page(p);
  }

  private void error(RedirectAttributes r, Map<String, String> p, String kind, String error) {
    r.addFlashAttribute("catalogError", error);
    r.addFlashAttribute("errorKind", kind);
    r.addFlashAttribute("inputForm", p);
  }

  private String redirect(RedirectAttributes r, Map<String, String> p, String id) {
    for (String key : new String[] { "status", "query", "sort", "page" })
      if (p.containsKey(key))
        r.addAttribute(key, p.get(key));
    if (p.containsKey("filterCategory"))
      r.addAttribute("category", p.get("filterCategory"));
    r.addAttribute("id", id);
    return "redirect:/admin/products/{id}";
  }
}
