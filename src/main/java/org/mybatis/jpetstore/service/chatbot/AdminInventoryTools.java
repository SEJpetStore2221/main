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
package org.mybatis.jpetstore.service.chatbot;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.mybatis.jpetstore.domain.StockStatus;
import org.mybatis.jpetstore.mapper.AdminStockMapper;
import org.springframework.stereotype.Service;

/**
 * 관리자 챗봇이 쓰는 재고 조회 도구. 모든 숫자는 여기서 DB 로 계산하고, Claude 는 이 결과를 문장으로만 바꾼다 (Claude 가 SQL 을 쓰거나 숫자를 지어내지 않게).
 * <p>
 * 발주 기준 (재고 관리 화면의 "부족" 기준과 같은 10개를 쓴다):
 * <ul>
 * <li>판매 중인 상품 중 재고가 {@value #LOW_STOCK}개 이하이거나, 최근 {@value #SALES_DAYS}일 판매 속도로 {@value #COVER_DAYS}일 안에 바닥나는 품목</li>
 * <li>추천 발주 수량 = 목표 재고 - 현재 재고. 목표 재고는 {@value #TARGET_DAYS}일 동안 팔릴 양과 {@value #MIN_TARGET}개 중 큰 값</li>
 * </ul>
 */
@Service
public class AdminInventoryTools {

  /** 재고 관리 화면의 "부족" 기준 (1~10개). */
  static final int LOW_STOCK = 10;
  /** 판매 속도를 계산하는 기간. */
  static final int SALES_DAYS = 30;
  /** 이 기간 안에 바닥날 것 같으면 발주 대상. */
  static final int COVER_DAYS = 14;
  /** 발주 후 이 기간 동안 버틸 만큼 채운다. */
  static final int TARGET_DAYS = 30;
  /** 판매가 거의 없어도 최소 이만큼은 채운다. */
  static final int MIN_TARGET = 20;
  /** 한 번에 보여 주는 최대 품목 수. */
  static final int MAX_ROWS = 15;

  static final String STOCK_SUMMARY = "stock_summary";
  static final String FIND_STOCK = "find_stock";
  static final String REORDER_LIST = "reorder_list";
  static final String TOP_SELLERS = "top_sellers";

  private static final Pattern ITEM_ID = Pattern.compile("(?i)\\bEST-\\d+\\b");
  private static final Pattern PRODUCT_ID = Pattern.compile("(?i)\\b[A-Z]{2}-[A-Z]{2,3}-\\d{2}\\b");

  private final AdminStockMapper stockMapper;

  public AdminInventoryTools(AdminStockMapper stockMapper) {
    this.stockMapper = stockMapper;
  }

  /** 도구 이름과 입력으로 실행한다. 모르는 도구면 IllegalArgumentException. */
  public String run(String tool, Map<String, Object> input) {
    switch (tool) {
      case STOCK_SUMMARY:
        return stockSummary();
      case FIND_STOCK:
        return findStock(input == null ? null : String.valueOf(input.getOrDefault("query", "")));
      case REORDER_LIST:
        return reorderList();
      case TOP_SELLERS:
        return topSellers(days(input == null ? null : input.get("days")));
      default:
        throw new IllegalArgumentException("unknown tool: " + tool);
    }
  }

  /** 전체 재고 상태 (품절/부족/충분 개수와 품절·부족 품목). */
  public String stockSummary() {
    List<StockStatus> all = stockMapper.getStockWithSales(SALES_DAYS);
    List<StockStatus> out = new ArrayList<>();
    List<StockStatus> low = new ArrayList<>();
    for (StockStatus s : all) {
      if (s.getQuantity() <= 0) {
        out.add(s);
      } else if (s.getQuantity() <= LOW_STOCK) {
        low.add(s);
      }
    }
    StringBuilder text = new StringBuilder();
    text.append("전체 품목 ").append(all.size()).append("개: 품절(0개 이하) ").append(out.size()).append("개, 부족(1~")
        .append(LOW_STOCK).append("개) ").append(low.size()).append("개, 충분(").append(LOW_STOCK + 1).append("개 이상) ")
        .append(all.size() - out.size() - low.size()).append("개\n");
    appendRows(text, "품절 품목", out);
    appendRows(text, "부족 품목", low);
    return text.toString().strip();
  }

  /** 상품 이름(한국어/영어), 상품 ID 또는 품목 ID 로 찾은 품목의 재고와 최근 판매량. */
  public String findStock(String query) {
    if (query == null || query.isBlank()) {
      return "찾을 상품 이름이나 품목 ID 가 없습니다.";
    }
    List<StockStatus> all = stockMapper.getStockWithSales(SALES_DAYS);
    List<StockStatus> found = matching(all, query);
    if (found.isEmpty()) {
      return "'" + query.strip() + "'에 해당하는 품목이 없습니다.";
    }
    StringBuilder text = new StringBuilder();
    text.append("검색 결과 ").append(found.size()).append("개 품목 (최근 ").append(SALES_DAYS).append("일 판매 기준)\n");
    appendRows(text, null, found);
    return text.toString().strip();
  }

  /** 지금 발주해야 하는 품목과 추천 발주 수량 (급한 순). */
  public String reorderList() {
    List<StockStatus> needed = new ArrayList<>();
    for (StockStatus s : stockMapper.getStockWithSales(SALES_DAYS)) {
      if (needsReorder(s)) {
        needed.add(s);
      }
    }
    needed.sort(Comparator.comparingDouble(AdminInventoryTools::daysLeftOrInfinity)
        .thenComparingInt(StockStatus::getQuantity).thenComparing(StockStatus::getItemId));
    StringBuilder text = new StringBuilder();
    text.append("발주 기준: 판매 중인 상품 중 재고 ").append(LOW_STOCK).append("개 이하이거나 최근 ").append(SALES_DAYS).append("일 판매 속도로 ")
        .append(COVER_DAYS).append("일 안에 바닥나는 품목. 추천 발주 수량 = 목표 재고 - 현재 재고 (목표 재고는 최근 ").append(TARGET_DAYS)
        .append("일 판매량과 ").append(MIN_TARGET).append("개 중 큰 값).\n");
    if (needed.isEmpty()) {
      text.append("지금 발주가 필요한 품목은 없습니다.");
      return text.toString();
    }
    text.append("발주 필요 품목 ").append(needed.size()).append("개\n");
    for (StockStatus s : needed.subList(0, Math.min(MAX_ROWS, needed.size()))) {
      text.append("- ").append(describe(s)).append(" | 추천 발주 ").append(suggestedOrder(s)).append("개\n");
    }
    if (needed.size() > MAX_ROWS) {
      text.append("(외 ").append(needed.size() - MAX_ROWS).append("개 품목)\n");
    }
    return text.toString().strip();
  }

  /** 최근 {@code days}일 동안 많이 팔린 품목. */
  public String topSellers(int days) {
    List<StockStatus> sold = new ArrayList<>();
    for (StockStatus s : stockMapper.getStockWithSales(days)) {
      if (s.getUnitsSold() > 0) {
        sold.add(s);
      }
    }
    sold.sort(Comparator.comparingInt(StockStatus::getUnitsSold).reversed().thenComparing(StockStatus::getItemId));
    if (sold.isEmpty()) {
      return "최근 " + days + "일 동안 팔린 품목이 없습니다.";
    }
    StringBuilder text = new StringBuilder();
    text.append("최근 ").append(days).append("일 판매량 순위\n");
    int rank = 1;
    for (StockStatus s : sold.subList(0, Math.min(10, sold.size()))) {
      text.append(rank++).append(". ").append(label(s)).append(" | ").append(days).append("일 판매 ")
          .append(s.getUnitsSold()).append("개 | 현재 재고 ").append(s.getQuantity()).append("개\n");
    }
    return text.toString().strip();
  }

  static boolean needsReorder(StockStatus s) {
    if (!s.isActive()) {
      return false;
    }
    double rate = dailyRate(s);
    return s.getQuantity() <= LOW_STOCK || rate > 0 && s.getQuantity() < rate * COVER_DAYS;
  }

  static int suggestedOrder(StockStatus s) {
    int target = Math.max(MIN_TARGET, (int) Math.ceil(dailyRate(s) * TARGET_DAYS));
    return Math.max(0, target - s.getQuantity());
  }

  /** 지금 판매 속도로 며칠 버티는지 (팔린 게 없으면 -1). */
  static int daysLeft(StockStatus s) {
    double rate = dailyRate(s);
    return rate > 0 ? (int) Math.floor(Math.max(0, s.getQuantity()) / rate) : -1;
  }

  private static double daysLeftOrInfinity(StockStatus s) {
    int days = daysLeft(s);
    return days < 0 ? Double.MAX_VALUE : days;
  }

  private static double dailyRate(StockStatus s) {
    return s.getUnitsSold() / (double) SALES_DAYS;
  }

  /** 질문에 들어 있는 품목 ID, 상품 ID, 상품 이름(한국어/영어)으로 고른 품목. */
  static List<StockStatus> matching(List<StockStatus> all, String query) {
    Set<String> itemIds = new LinkedHashSet<>();
    Matcher item = ITEM_ID.matcher(query);
    while (item.find()) {
      itemIds.add(item.group().toUpperCase(Locale.ROOT));
    }
    Set<String> productIds = new LinkedHashSet<>();
    Matcher product = PRODUCT_ID.matcher(query);
    while (product.find()) {
      productIds.add(product.group().toUpperCase(Locale.ROOT));
    }
    Map<String, String> englishNames = new HashMap<>();
    for (StockStatus s : all) {
      englishNames.put(s.getProductId(), s.getProductName());
    }
    productIds.addAll(KoreanProductNames.findMentioned(query, englishNames));

    List<StockStatus> found = new ArrayList<>();
    for (StockStatus s : all) {
      if (itemIds.contains(s.getItemId()) || productIds.contains(s.getProductId())) {
        found.add(s);
      }
    }
    return found;
  }

  private static void appendRows(StringBuilder text, String title, List<StockStatus> rows) {
    if (rows.isEmpty()) {
      return;
    }
    if (title != null) {
      text.append(title).append(":\n");
    }
    for (StockStatus s : rows.subList(0, Math.min(MAX_ROWS, rows.size()))) {
      text.append("- ").append(describe(s)).append('\n');
    }
    if (rows.size() > MAX_ROWS) {
      text.append("(외 ").append(rows.size() - MAX_ROWS).append("개 품목)\n");
    }
  }

  private static String describe(StockStatus s) {
    StringBuilder row = new StringBuilder(label(s));
    row.append(" | 재고 ").append(s.getQuantity()).append("개 | 최근 ").append(SALES_DAYS).append("일 판매 ")
        .append(s.getUnitsSold()).append("개");
    int days = daysLeft(s);
    if (days >= 0) {
      row.append(" | 지금 속도로 약 ").append(days).append("일 분량");
    }
    if (!s.isActive()) {
      row.append(" | 판매 중지 상품");
    }
    return row.toString();
  }

  private static String label(StockStatus s) {
    String korean = KoreanProductNames.namesOf(s.getProductId());
    String name = korean.isEmpty() ? s.getProductName() : korean.split(",")[0].strip() + "(" + s.getProductName() + ")";
    return s.getItemId() + " " + name + (s.getOption() == null || s.getOption().isBlank() ? "" : " " + s.getOption());
  }

  private static int days(Object value) {
    int days;
    try {
      days = value == null ? SALES_DAYS : (int) Math.round(Double.parseDouble(String.valueOf(value)));
    } catch (NumberFormatException e) {
      days = SALES_DAYS;
    }
    return Math.max(1, Math.min(365, days));
  }

}
