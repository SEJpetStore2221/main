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
package org.mybatis.jpetstore.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mybatis.jpetstore.domain.StockStatus;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.transaction.annotation.Transactional;

@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = MapperTestContext.class)
@Transactional
class AdminStockMapperTest {

  @Autowired
  private AdminStockMapper mapper;

  @Autowired
  private JdbcTemplate jdbcTemplate;

  @Test
  void everyItemIsListedWithItsStockAndRecentSales() {
    jdbcTemplate.update("UPDATE inventory SET qty = 4 WHERE itemid = 'EST-20'");
    // goldfish: 3 sold today and 5 sold 40 days ago, which is outside a 30-day window
    insertOrder(9101, "now()");
    insertLineItem(9101, 1, "EST-20", 3);
    insertOrder(9102, "now() - interval '40 days'");
    insertLineItem(9102, 1, "EST-20", 5);

    List<StockStatus> stock = mapper.getStockWithSales(30);

    assertThat(stock).hasSize(jdbcTemplate.queryForObject("SELECT count(*) FROM inventory", Integer.class));
    StockStatus goldfish = stock.stream().filter(s -> s.getItemId().equals("EST-20")).findFirst().orElseThrow();
    assertThat(goldfish.getProductId()).isEqualTo("FI-FW-02");
    assertThat(goldfish.getProductName()).isEqualTo("Goldfish");
    assertThat(goldfish.getQuantity()).isEqualTo(4);
    assertThat(goldfish.getUnitsSold()).isEqualTo(3);
    assertThat(goldfish.isActive()).isTrue();
    assertThat(mapper.getStockWithSales(60).stream().filter(s -> s.getItemId().equals("EST-20")).findFirst()
        .orElseThrow().getUnitsSold()).isEqualTo(8);
  }

  @Test
  void demoStockScriptLeavesTwoItemsLow() {
    // 13-admin-assistant-demo-stock.sql: EST-4 to 3 and EST-26 to 5 (no other test uses these two items).
    // Its stock-history rows are not checked: other integration tests clear that table.
    List<StockStatus> stock = mapper.getStockWithSales(30);

    assertThat(stock.stream().filter(s -> s.getItemId().equals("EST-4")).findFirst().orElseThrow().getQuantity())
        .isEqualTo(3);
    assertThat(stock.stream().filter(s -> s.getItemId().equals("EST-26")).findFirst().orElseThrow().getQuantity())
        .isEqualTo(5);
  }

  private void insertOrder(int orderId, String orderDate) {
    jdbcTemplate.update("INSERT INTO orders (orderid, userid, orderdate, shipaddr1, shipcity, shipstate, shipzip,"
        + " shipcountry, billaddr1, billcity, billstate, billzip, billcountry, courier, totalprice, billtofirstname,"
        + " billtolastname, shiptofirstname, shiptolastname, creditcard, exprdate, cardtype, locale)"
        + " VALUES (?, 'j2ee', " + orderDate
        + ", 'a', 'c', 's', 'z', 'KR', 'a', 'c', 's', 'z', 'KR', 'UPS', 55.50, 'f', 'l', 'f', 'l',"
        + " '999 9999 9999 9999', '12/03', 'Visa', 'CA')", orderId);
  }

  private void insertLineItem(int orderId, int lineNum, String itemId, int quantity) {
    jdbcTemplate.update(
        "INSERT INTO lineitem (orderid, linenum, itemid, quantity, unitprice) VALUES (?, ?, ?, ?, 18.50)", orderId,
        lineNum, itemId, quantity);
  }

}
