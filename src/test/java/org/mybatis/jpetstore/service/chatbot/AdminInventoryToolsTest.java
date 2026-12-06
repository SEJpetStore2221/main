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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mybatis.jpetstore.domain.StockStatus;
import org.mybatis.jpetstore.mapper.AdminStockMapper;

@ExtendWith(MockitoExtension.class)
class AdminInventoryToolsTest {

  @Mock
  private AdminStockMapper stockMapper;

  @InjectMocks
  private AdminInventoryTools tools;

  @Test
  void lowStockAndFastSellingItemsNeedReorder() {
    // 30 units sold in 30 days = 1 a day: 13 left lasts under 14 days, 40 left does not
    StockStatus low = stock("EST-20", "FI-FW-02", "Goldfish", 3, 0, true);
    StockStatus fast = stock("EST-6", "K9-BD-01", "Bulldog", 13, 30, true);
    StockStatus fine = stock("EST-7", "K9-BD-01", "Bulldog", 40, 30, true);
    StockStatus inactive = stock("EST-1", "FI-SW-01", "Angelfish", 0, 0, false);

    assertThat(AdminInventoryTools.needsReorder(low)).isTrue();
    assertThat(AdminInventoryTools.needsReorder(fast)).isTrue();
    assertThat(AdminInventoryTools.needsReorder(fine)).isFalse();
    assertThat(AdminInventoryTools.needsReorder(inactive)).isFalse();
    // fill up to 30 days of sales, but at least 20
    assertThat(AdminInventoryTools.suggestedOrder(low)).isEqualTo(17);
    assertThat(AdminInventoryTools.suggestedOrder(fast)).isEqualTo(17);
    assertThat(AdminInventoryTools.daysLeft(fast)).isEqualTo(13);
    assertThat(AdminInventoryTools.daysLeft(low)).isEqualTo(-1);
  }

  @Test
  void reorderListPutsTheMostUrgentFirstAndSkipsItemsThatAreFine() {
    when(stockMapper.getStockWithSales(AdminInventoryTools.SALES_DAYS)).thenReturn(List.of(
        stock("EST-20", "FI-FW-02", "Goldfish", 3, 0, true), stock("EST-6", "K9-BD-01", "Bulldog", 13, 30, true),
        stock("EST-7", "K9-BD-01", "Bulldog", 9000, 30, true), stock("EST-1", "FI-SW-01", "Angelfish", 0, 0, false)));

    String text = tools.reorderList();

    assertThat(text).contains("발주 필요 품목 2개").doesNotContain("EST-7").doesNotContain("EST-1 ");
    assertThat(text.indexOf("EST-6")).isLessThan(text.indexOf("EST-20"));
    assertThat(text).contains("EST-20 금붕어(Goldfish)").contains("추천 발주 17개");
  }

  @Test
  void reorderListSaysSoWhenNothingIsNeeded() {
    when(stockMapper.getStockWithSales(AdminInventoryTools.SALES_DAYS))
        .thenReturn(List.of(stock("EST-20", "FI-FW-02", "Goldfish", 9990, 3, true)));

    assertThat(tools.reorderList()).contains("발주 기준").contains("지금 발주가 필요한 품목은 없습니다.");
  }

  @Test
  void reorderRuleStatesTheFormulaNotAMinimumOrderQuantity() {
    when(stockMapper.getStockWithSales(AdminInventoryTools.SALES_DAYS)).thenReturn(List.of());

    // "최소 20개" 로 쓰면 AI 가 "추천 수량은 최소 20개"로 옮겨, 15개 같은 실제 추천 수량과 어긋나 보였다
    assertThat(tools.reorderList()).contains("추천 발주 수량 = 목표 재고 - 현재 재고").contains("목표 재고는 최근 30일 판매량과 20개 중 큰 값")
        .doesNotContain("최소 20");
  }

  @Test
  void summaryCountsOutLowAndAvailableItems() {
    when(stockMapper.getStockWithSales(AdminInventoryTools.SALES_DAYS))
        .thenReturn(List.of(stock("EST-1", "FI-SW-01", "Angelfish", 0, 0, true),
            stock("EST-20", "FI-FW-02", "Goldfish", 10, 0, true), stock("EST-6", "K9-BD-01", "Bulldog", 11, 0, true)));

    String text = tools.stockSummary();

    assertThat(text).startsWith("전체 품목 3개: 품절(0개 이하) 1개, 부족(1~10개) 1개, 충분(11개 이상) 1개");
    assertThat(text).contains("품절 품목:\n- EST-1").contains("부족 품목:\n- EST-20");
  }

  @Test
  void findsItemsByKoreanNameEnglishNameOrItemId() {
    when(stockMapper.getStockWithSales(AdminInventoryTools.SALES_DAYS)).thenReturn(List.of(
        stock("EST-20", "FI-FW-02", "Goldfish", 9990, 3, true), stock("EST-21", "FI-FW-02", "Goldfish", 9980, 0, true),
        stock("EST-6", "K9-BD-01", "Bulldog", 50, 0, true)));

    assertThat(tools.findStock("금붕어 재고 몇 개 남았어?")).contains("EST-20").contains("EST-21").doesNotContain("EST-6");
    assertThat(tools.findStock("bulldog")).contains("EST-6 불독(Bulldog)").contains("재고 50개");
    assertThat(tools.findStock("est-21 은?")).contains("EST-21").doesNotContain("EST-20");
    assertThat(tools.findStock("코끼리")).isEqualTo("'코끼리'에 해당하는 품목이 없습니다.");
  }

  @Test
  void topSellersAreOrderedByUnitsSoldInTheAskedPeriod() {
    when(stockMapper.getStockWithSales(7)).thenReturn(List.of(stock("EST-20", "FI-FW-02", "Goldfish", 100, 2, true),
        stock("EST-6", "K9-BD-01", "Bulldog", 50, 5, true), stock("EST-7", "K9-BD-01", "Bulldog", 50, 0, true)));

    String text = tools.topSellers(7);

    assertThat(text).startsWith("최근 7일 판매량 순위").contains("1. EST-6").contains("2. EST-20").doesNotContain("EST-7");
  }

  @Test
  void runDispatchesByToolNameAndClampsDays() {
    when(stockMapper.getStockWithSales(anyInt())).thenReturn(List.of());

    assertThat(tools.run(AdminInventoryTools.TOP_SELLERS, Map.of("days", 9999))).contains("최근 365일");
    verify(stockMapper).getStockWithSales(365);
    assertThatThrownBy(() -> tools.run("drop_table", Map.of())).isInstanceOf(IllegalArgumentException.class);
  }

  static StockStatus stock(String itemId, String productId, String name, int quantity, int sold, boolean active) {
    StockStatus s = new StockStatus();
    s.setItemId(itemId);
    s.setProductId(productId);
    s.setProductName(name);
    s.setQuantity(quantity);
    s.setUnitsSold(sold);
    s.setActive(active);
    return s;
  }

}
