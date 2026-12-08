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

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.mybatis.jpetstore.domain.Order;
import org.mybatis.jpetstore.mapper.AdminOperationsMapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AdminOperationsService {
  /** Largest stock an admin can enter. */
  private static final int MAX_QUANTITY = 1000000;

  private final AdminOperationsMapper mapper;
  private final AdminAccessService access;

  public AdminOperationsService(AdminOperationsMapper mapper, AdminAccessService access) {
    this.mapper = mapper;
    this.access = access;
  }

  public Map<String, Object> filter(String user, boolean orders, String status, String query, String sort, String from,
      String to) {
    access.requireAdmin(user);
    if (!(orders ? Set.of("ALL", "P", "S", "D") : Set.of("ALL", "OUT", "LOW", "AVAILABLE")).contains(status)
        || !(orders ? Set.of("NEW", "OLD", "AMOUNT") : Set.of("LOW", "HIGH", "NAME")).contains(sort))
      throw error(HttpStatus.BAD_REQUEST, "필터를 확인하세요.");
    if (query.length() > 100)
      throw error(HttpStatus.BAD_REQUEST, "검색어는 100자 이하로 입력하세요.");
    if (orders) {
      try {
        LocalDate start = from.isEmpty() ? null : LocalDate.parse(from);
        LocalDate end = to.isEmpty() ? null : LocalDate.parse(to);
        if (start != null && end != null && start.isAfter(end))
          throw error(HttpStatus.BAD_REQUEST, "기간을 확인하세요.");
      } catch (DateTimeParseException ex) {
        throw error(HttpStatus.BAD_REQUEST, "날짜를 확인하세요.");
      }
    }
    Map<String, Object> f = new LinkedHashMap<>();
    f.put("status", status);
    f.put("query", query.strip());
    f.put("sort", sort);
    f.put("from", from);
    f.put("to", to);
    return f;
  }

  public Map<String, Object> orderSummary(Map<String, Object> filter) {
    return mapper.orderSummary(filter);
  }

  public int count(boolean orders, Map<String, Object> filter) {
    return orders ? mapper.countOrders(filter) : mapper.countInventory(filter);
  }

  public List<?> list(boolean orders, Map<String, Object> filter, int page) {
    if (page < 1 || page > AdminModerationRules.MAX_PAGE)
      throw error(HttpStatus.BAD_REQUEST, "페이지를 확인하세요.");
    filter.put("offset", (page - 1) * AdminModerationRules.PAGE_SIZE);
    return orders ? mapper.orders(filter) : mapper.inventory(filter);
  }

  public Order order(String user, int id) {
    access.requireAdmin(user);
    Order order = mapper.order(id);
    if (order == null)
      throw error(HttpStatus.NOT_FOUND, "주문을 찾을 수 없습니다.");
    return order;
  }

  public Map<String, Object> stock(String user, String id) {
    access.requireAdmin(user);
    Map<String, Object> stock = mapper.stock(id);
    if (stock == null)
      throw error(HttpStatus.NOT_FOUND, "재고 항목을 찾을 수 없습니다.");
    return stock;
  }

  public List<Map<String, Object>> lines(String user, int id) {
    order(user, id);
    return mapper.orderLines(id);
  }

  public List<Map<String, Object>> orderHistory(String user, int id) {
    order(user, id);
    return mapper.orderHistory(id);
  }

  public List<Map<String, Object>> stockHistory(String user, String id) {
    stock(user, id);
    return mapper.stockHistory(id);
  }

  @Transactional
  public void changeOrder(String user, int id, String expected, String next, String reason) {
    access.requireAdmin(user);
    reason = reason(reason);
    if (mapper.lockOrder(id) == null)
      throw error(HttpStatus.NOT_FOUND, "주문을 찾을 수 없습니다.");
    String current = mapper.order(id).getStatus();
    if (!current.equals(expected))
      throw error(HttpStatus.CONFLICT, "다른 관리자가 주문 상태를 변경했습니다. 최신 상태를 확인하세요.");
    if (!isNextStatus(current, next))
      throw error(HttpStatus.BAD_REQUEST, "배송 준비 → 배송 중 → 배송 완료 순서로 변경할 수 있습니다.");
    if (mapper.changeOrder(id, next) != 1)
      throw error(HttpStatus.CONFLICT, "주문 상태가 변경되었습니다.");
    mapper.orderEvent(id, current, next, user, reason);
  }

  @Transactional
  public void changeStock(String user, String id, long expected, int qty, String reason) {
    access.requireAdmin(user);
    reason = reason(reason);
    if (qty < 0 || qty > MAX_QUANTITY || expected < 0)
      throw error(HttpStatus.BAD_REQUEST, "수량은 0~1,000,000 범위로 입력하세요.");
    Map<String, Object> row = mapper.lockStock(id);
    if (row == null)
      throw error(HttpStatus.NOT_FOUND, "재고 항목을 찾을 수 없습니다.");
    long version = ((Number) row.get("version")).longValue();
    int old = ((Number) row.get("qty")).intValue();
    if (version != expected)
      throw error(HttpStatus.CONFLICT, "주문 또는 다른 관리자가 재고를 변경했습니다. 최신 수량을 확인하세요.");
    if (old == qty)
      throw error(HttpStatus.BAD_REQUEST, "현재 수량과 같습니다.");
    if (mapper.changeStock(id, qty, expected) != 1)
      throw error(HttpStatus.CONFLICT, "재고가 변경되었습니다.");
    mapper.stockEvent(id, old, qty, user, reason);
  }

  /** Orders move only forward: P (배송 준비) → S (배송 중) → D (배송 완료). */
  private static boolean isNextStatus(String current, String next) {
    return ("P".equals(current) && "S".equals(next)) || ("S".equals(current) && "D".equals(next));
  }

  private String reason(String reason) {
    if (reason == null || reason.isBlank() || reason.strip().length() > 500)
      throw error(HttpStatus.BAD_REQUEST, "변경 사유를 1~500자로 입력하세요.");
    return reason.strip();
  }

  private ResponseStatusException error(HttpStatus status, String message) {
    return new ResponseStatusException(status, message);
  }
}
