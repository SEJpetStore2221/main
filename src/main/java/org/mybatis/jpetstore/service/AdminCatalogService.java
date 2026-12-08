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
package org.mybatis.jpetstore.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import org.mybatis.jpetstore.mapper.AdminCatalogMapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.HtmlUtils;

@Service
public class AdminCatalogService {
  /** Base quiz questions a product needs before it can go on sale. */
  private static final int MIN_BASE_QUIZ_COUNT = QuizService.QUESTIONS_PER_ANIMAL;
  /** Largest price and largest stock an admin can enter. */
  private static final BigDecimal MAX_PRICE = new BigDecimal("99999999.99");
  private static final int MAX_QUANTITY = 1000000;

  private final AdminCatalogMapper mapper;
  private final AdminAccessService access;

  public AdminCatalogService(AdminCatalogMapper mapper, AdminAccessService access) {
    this.mapper = mapper;
    this.access = access;
  }

  public void requireAdmin(String user) {
    access.requireAdmin(user);
  }

  public List<Map<String, Object>> categories(String user) {
    requireAdmin(user);
    return mapper.categories();
  }

  public Map<String, Object> filter(String user, Map<String, String> input) {
    requireAdmin(user);
    String status = input.getOrDefault("status", "ALL");
    String sort = input.getOrDefault("sort", "NAME");
    String category = input.getOrDefault("category", "");
    if (!Set.of("ALL", "ACTIVE", "ARCHIVED").contains(status) || !Set.of("NAME", "ID").contains(sort))
      throw bad("필터를 확인하세요.");
    if (!category.isEmpty() && categories(user).stream().noneMatch(c -> category.equals(c.get("id"))))
      throw bad("카테고리를 확인하세요.");
    Map<String, Object> f = new HashMap<>();
    f.put("status", status);
    f.put("sort", sort);
    f.put("category", category);
    f.put("query", text(input, "query", 0, 100));
    return f;
  }

  public int count(String user, Map<String, Object> f) {
    requireAdmin(user);
    return mapper.countProducts(f);
  }

  public List<Map<String, Object>> products(String user, Map<String, Object> f, int page) {
    requireAdmin(user);
    f.put("offset", offset(page));
    return mapper.products(f);
  }

  public Map<String, Object> product(String user, String id) {
    requireAdmin(user);
    Map<String, Object> p = mapper.product(id);
    if (p == null)
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "상품을 찾을 수 없습니다.");
    return p;
  }

  public List<Map<String, Object>> options(String user, String id) {
    product(user, id);
    return mapper.options(id);
  }

  public List<Map<String, Object>> history(String user, String id) {
    product(user, id);
    return mapper.history(id);
  }

  @Transactional
  public void create(String user, Map<String, String> input) {
    requireAdmin(user);
    Map<String, Object> v = values(user, input);
    if (Boolean.TRUE.equals(v.get("active")))
      throw bad("신규 상품은 판매 중지로 등록하고 기본 퀴즈 3개 이상 준비 후 판매를 시작하세요.");
    String id = id(input, "id");
    String itemId = id(input, "itemId");
    v.put("id", id);
    v.put("itemId", itemId);
    v.put("label", safeName(input, "label"));
    v.put("price", price(input));
    int qty = quantity(input);
    if (mapper.product(id) != null)
      throw bad("이미 사용 중인 상품 번호입니다.");
    mapper.insertProduct(v);
    mapper.insertOption(v);
    mapper.insertInventory(itemId, qty);
    mapper.event(id, user, "등록", "상품 및 첫 옵션 등록: " + itemId + " / $" + v.get("price") + " / 재고 " + qty,
        text(input, "reason", 1, 500));
  }

  @Transactional
  public void update(String user, String id, Map<String, String> input) {
    requireAdmin(user);
    Map<String, Object> row = lock(id, input);
    // Existing trusted image markup is preserved only when the description is unchanged.
    boolean descriptionKept = Objects.equals(input.getOrDefault("description", ""), row.get("description"));
    Map<String, String> fields = new HashMap<>(input);
    if (descriptionKept)
      fields.put("description", "");
    Map<String, Object> v = values(user, fields);
    v.put("id", id);
    v.put("version", row.get("version"));
    if (descriptionKept)
      v.put("description", row.get("description"));
    boolean contentChanged = !Objects.equals(v.get("category"), row.get("category"))
        || !Objects.equals(v.get("description"), row.get("description"));
    boolean reviewRequired = Boolean.TRUE.equals(row.get("quizReviewRequired"));
    boolean reviewed = "true".equals(input.get("baseReviewed"));
    boolean enoughBaseQuiz = ((Number) row.get("baseQuizCount")).intValue() >= MIN_BASE_QUIZ_COUNT;
    if (reviewed && !enoughBaseQuiz)
      throw bad("기본 퀴즈 3개 이상을 준비한 뒤 확인하세요.");
    if (Boolean.TRUE.equals(v.get("active")) && !contentChanged) {
      if (!enoughBaseQuiz)
        throw bad("판매 시작에는 기본 퀴즈가 3개 이상 필요합니다.");
      if (reviewRequired && !reviewed)
        throw bad("변경된 상품 설명에 맞는 기본 퀴즈인지 확인해 주세요.");
    }
    v.put("contentIncrement", contentChanged ? 1 : 0);
    v.put("quizReviewRequired", contentChanged || (reviewRequired && !reviewed));
    if (contentChanged)
      v.put("active", false);
    if (Objects.equals(v.get("name"), row.get("name")) && Objects.equals(v.get("category"), row.get("category"))
        && Objects.equals(v.get("description"), row.get("description"))
        && Objects.equals(v.get("active"), row.get("active"))
        && Objects.equals(v.get("quizReviewRequired"), row.get("quizReviewRequired")))
      throw bad("변경된 내용이 없습니다.");
    if (mapper.saveProduct(v) != 1)
      throw conflict();
    String detail = "이름: " + row.get("name") + " → " + v.get("name") + " / 카테고리: " + row.get("category") + " → "
        + v.get("category") + " / 판매: " + row.get("active") + " → " + v.get("active");
    if (!Objects.equals(v.get("description"), row.get("description")))
      detail += " / 설명 수정";
    mapper.event(id, user, "정보 수정", detail, text(input, "reason", 1, 500));
  }

  @Transactional
  public void option(String user, String id, String itemId, Map<String, String> input, boolean create) {
    requireAdmin(user);
    lock(id, input);
    String reason = text(input, "reason", 1, 500);
    String label = safeName(input, "label");
    BigDecimal price = price(input);
    Map<String, Object> v = new HashMap<>();
    v.put("id", id);
    v.put("itemId", create ? id(input, "itemId") : itemId);
    v.put("label", label);
    v.put("price", price);
    String detail;
    if (create) {
      int qty = quantity(input);
      mapper.insertOption(v);
      mapper.insertInventory((String) v.get("itemId"), qty);
      detail = v.get("itemId") + " / $" + price + " / 재고 " + qty;
    } else {
      Map<String, Object> old = mapper.options(id).stream().filter(i -> itemId.equals(i.get("itemId"))).findFirst()
          .orElseThrow(() -> bad("옵션을 찾을 수 없습니다."));
      if (price.compareTo((BigDecimal) old.get("price")) == 0 && label.equals(old.get("label")))
        throw bad("변경된 내용이 없습니다.");
      if (mapper.saveOption(v) != 1)
        throw conflict();
      detail = itemId + " / 이름: " + old.get("label") + " → " + label + " / 가격: " + old.get("price") + " → " + price;
    }
    mapper.advanceVersion(id);
    mapper.event(id, user, create ? "옵션 등록" : "옵션 수정", detail, reason);
  }

  private Map<String, Object> lock(String id, Map<String, String> input) {
    Map<String, Object> row = mapper.lockProduct(id);
    if (row == null)
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "상품을 찾을 수 없습니다.");
    try {
      if (((Number) row.get("version")).longValue() != Long.parseLong(input.getOrDefault("version", "")))
        throw conflict();
    } catch (NumberFormatException ex) {
      throw bad("페이지를 새로고침하세요.");
    }
    return row;
  }

  private Map<String, Object> values(String user, Map<String, String> input) {
    String category = text(input, "category", 1, 10);
    if (categories(user).stream().noneMatch(c -> category.equals(c.get("id"))))
      throw bad("카테고리를 선택하세요.");
    String active = input.getOrDefault("active", "");
    if (!Set.of("true", "false").contains(active))
      throw bad("판매 상태를 선택하세요.");
    Map<String, Object> v = new HashMap<>();
    v.put("name", safeName(input, "name"));
    v.put("category", category);
    v.put("active", Boolean.valueOf(active));
    String description = HtmlUtils.htmlEscape(text(input, "description", 0, 255));
    if (description.length() > 255)
      throw bad("설명을 더 짧게 입력하세요.");
    v.put("description", description);
    return v;
  }

  private String safeName(Map<String, String> input, String key) {
    String value = text(input, key, 1, 80);
    if (value.contains("<") || value.contains(">"))
      throw bad("상품명과 옵션명에는 HTML 태그를 입력할 수 없습니다.");
    return value;
  }

  private String text(Map<String, String> i, String key, int min, int max) {
    String s = i.getOrDefault(key, "").strip();
    if (s.length() < min || s.length() > max)
      throw bad("입력 길이를 확인하세요: " + key + " (" + min + "~" + max + "자)");
    return s;
  }

  private String id(Map<String, String> i, String key) {
    String id = text(i, key, 1, 10);
    if (!id.matches("[A-Z0-9][A-Z0-9_-]{0,9}"))
      throw bad("번호는 영문 대문자·숫자·밑줄·하이픈으로 10자 이하 입력하세요.");
    return id;
  }

  private BigDecimal price(Map<String, String> i) {
    try {
      BigDecimal p = new BigDecimal(i.getOrDefault("price", ""));
      if (p.signum() < 0 || p.compareTo(MAX_PRICE) > 0 || p.scale() > 2)
        throw bad("가격은 0 이상, 소수 둘째 자리까지 입력하세요.");
      return p;
    } catch (NumberFormatException e) {
      throw bad("가격을 숫자로 입력하세요.");
    }
  }

  private int quantity(Map<String, String> i) {
    try {
      int n = Integer.parseInt(i.getOrDefault("qty", ""));
      if (n < 0 || n > MAX_QUANTITY)
        throw bad("재고는 0~1,000,000으로 입력하세요.");
      return n;
    } catch (NumberFormatException e) {
      throw bad("재고를 정수로 입력하세요.");
    }
  }

  private int offset(int page) {
    if (page < 1 || page > AdminModerationRules.MAX_PAGE)
      throw bad("페이지를 확인하세요.");
    return (page - 1) * AdminModerationRules.PAGE_SIZE;
  }

  public Map<String, Object> period(String user, String from, String to) {
    requireAdmin(user);
    try {
      LocalDate a = LocalDate.parse(from);
      LocalDate b = LocalDate.parse(to);
      if (a.isAfter(b) || b.isAfter(a.plusDays(365)) || a.getYear() < 2000 || b.getYear() > 2100)
        throw bad("기간은 2000~2100년 사이, 최대 366일로 선택하세요.");
    } catch (DateTimeParseException e) {
      throw bad("조회 기간을 확인하세요.");
    }
    return new HashMap<>(Map.of("from", from, "to", to));
  }

  @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
  public Map<String, Object> report(String user, Map<String, Object> f, int page) {
    requireAdmin(user);
    int count = mapper.rankingCount(f);
    int size = AdminModerationRules.PAGE_SIZE;
    page = Math.min(page, Math.max(1, (count + size - 1) / size));
    f.put("offset", offset(page));
    Map<String, Object> result = new HashMap<>();
    result.put("totals", mapper.totals(f));
    result.put("daily", mapper.daily(f));
    result.put("ranking", mapper.ranking(f));
    result.put("rankingCount", count);
    result.put("workload", mapper.workload());
    return result;
  }

  private ResponseStatusException bad(String m) {
    return new ResponseStatusException(HttpStatus.BAD_REQUEST, m);
  }

  private ResponseStatusException conflict() {
    return new ResponseStatusException(HttpStatus.CONFLICT, "다른 관리자가 상품을 변경했습니다. 최신 내용을 확인하고 다시 저장하세요.");
  }
}
