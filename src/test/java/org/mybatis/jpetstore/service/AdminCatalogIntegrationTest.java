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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mybatis.jpetstore.domain.Cart;
import org.mybatis.jpetstore.domain.Order;
import org.mybatis.jpetstore.mapper.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = AdminCatalogIntegrationTest.Config.class)
class AdminCatalogIntegrationTest {
  @Configuration
  @EnableTransactionManagement
  @Import(MapperTestContext.class)
  static class Config {
    @Bean
    AdminAccessService access(AdminAccessMapper m) {
      return new AdminAccessService(m);
    }

    @Bean
    AdminCatalogService catalog(AdminCatalogMapper m, AdminAccessService a) {
      return new AdminCatalogService(m, a);
    }

    @Bean
    QuizService quizService(QuizMapper q, QuizResultMapper r) {
      return new QuizService(q, r);
    }

    @Bean
    ReviewQuizCandidateService candidates(AdminQuizMapper mapper) {
      return new ReviewQuizCandidateService(mapper);
    }

    @Bean
    OrderService checkout(ItemMapper i, LineItemMapper l, OrderMapper o, SequenceMapper s) {
      return new OrderService(i, o, s, l);
    }
  }

  @Autowired
  AdminCatalogService service;
  @Autowired
  AdminCatalogMapper mapper;
  @Autowired
  JdbcTemplate jdbc;
  @Autowired
  OrderMapper orders;
  @Autowired
  AccountMapper accounts;
  @Autowired
  ItemMapper items;
  @Autowired
  ProductMapper products;
  @Autowired
  OrderService checkout;

  @BeforeEach
  void seed() {
    jdbc.update("insert into adminuser(userid) values('j2ee') on conflict do nothing");
    jdbc.update("delete from admin_product_event");
    jdbc.update("delete from inventory where itemid in ('NEW-I','MORE-I')");
    jdbc.update("delete from item where itemid in ('NEW-I','MORE-I')");
    jdbc.update("delete from product where productid='NEW-P'");
    jdbc.update("update product set name='Angelfish',active=true,version=0 where productid='FI-SW-01'");
    jdbc.update("update item set listprice=16.50 where itemid='EST-1'");
    jdbc.update("delete from lineitem where orderid in (99201,99202)");
    jdbc.update("delete from orderstatus where orderid in (99201,99202)");
    jdbc.update("delete from orders where orderid in (99201,99202)");
    for (int id : new int[] { 99201, 99202 }) {
      Order o = new Order();
      o.initOrder(accounts.getAccountByUsername("j2ee"), new Cart());
      o.setOrderId(id);
      o.setTotalPrice(new BigDecimal("40.00"));
      o.setOrderDate(LocalDateTime.parse(id == 99201 ? "2026-12-01T23:59:59" : "2026-12-02T00:00:00"));
      orders.insertOrder(o);
      orders.insertOrderStatus(o);
      jdbc.update("insert into lineitem(orderid,linenum,itemid,quantity,unitprice) values(?,1,'EST-1',2,10)", id);
      jdbc.update("insert into lineitem(orderid,linenum,itemid,quantity,unitprice) values(?,2,'EST-2',1,20)", id);
    }
  }

  Map<String, String> input() {
    return new HashMap<>(Map.of("id", "NEW-P", "itemId", "NEW-I", "name", "새 상품", "category", "FISH", "description",
        "설명", "active", "false", "label", "기본 옵션", "price", "12.50", "qty", "3", "reason", "등록"));
  }

  Map<String, String> edit() {
    Map<String, String> m = new HashMap<>();
    Map<String, Object> old = service.product("j2ee", "FI-SW-01");
    for (String k : new String[] { "name", "category", "description", "active", "version" })
      m.put(k, String.valueOf(old.get(k)));
    m.put("reason", "테스트 수정");
    return m;
  }

  @Test
  void registrationCreatesCompleteOptionAndDuplicateRollsBack() {
    service.create("j2ee", input());
    assertThat(service.options("j2ee", "NEW-P")).hasSize(1);
    assertThat(items.getInventoryQuantity("NEW-I")).isEqualTo(3);
    assertThat(service.history("j2ee", "NEW-P")).hasSize(1);
    Map<String, String> duplicate = input();
    duplicate.put("id", "BAD-P");
    duplicate.put("itemId", "EST-1");
    assertThatThrownBy(() -> service.create("j2ee", duplicate))
        .isInstanceOf(org.springframework.dao.DuplicateKeyException.class);
    assertThat(mapper.product("BAD-P")).isNull();
  }

  @Test
  void archiveFiltersCatalogButPreservesHistoricalOrders() {
    Map<String, String> m = edit();
    m.put("active", "false");
    service.update("j2ee", "FI-SW-01", m);
    assertThat(products.getProductListByCategory("FISH")).noneMatch(p -> p.getProductId().equals("FI-SW-01"));
    assertThat(items.getAllItemList()).noneMatch(i -> i.getProduct().getProductId().equals("FI-SW-01"));
    assertThat(items.getItem("EST-1").getProduct().isActive()).isFalse();
    assertThat(orders.getOrder(99201)).isNotNull();
    Map<String, String> resume = edit();
    resume.put("active", "true");
    service.update("j2ee", "FI-SW-01", resume);
    assertThat(products.getProduct("FI-SW-01").isActive()).isTrue();
  }

  @Test
  void priceChangesPreserveHistoryAndInvalidateOldQuotes() {
    Map<String, String> m = Map.of("version", "0", "price", "19.50", "label", "수정 옵션", "reason", "가격 변경");
    service.option("j2ee", "FI-SW-01", "EST-1", m, false);
    assertThat(items.getItem("EST-1").getListPrice()).isEqualByComparingTo("19.50");
    assertThat(
        jdbc.queryForObject("select unitprice from lineitem where orderid=99201 and linenum=1", BigDecimal.class))
            .isEqualByComparingTo("10");
    Order quote = new Order();
    org.mybatis.jpetstore.domain.LineItem line = new org.mybatis.jpetstore.domain.LineItem();
    line.setItemId("EST-1");
    line.setQuantity(1);
    line.setUnitPrice(new BigDecimal("16.50"));
    quote.addLineItem(line);
    assertThatThrownBy(() -> checkout.insertOrder(quote)).isInstanceOf(ResponseStatusException.class);
    assertThatThrownBy(() -> service.option("j2ee", "FI-SW-01", "EST-1", m, false))
        .isInstanceOf(ResponseStatusException.class);
  }

  @Test
  void reportUsesOrderTotalsAndSnapshotPricesWithoutJoinMultiplication() {
    Map<String, Object> report = service.report("j2ee", service.period("j2ee", "2026-11-30", "2026-12-01"), 99);
    Map<?, ?> total = (Map<?, ?>) report.get("totals");
    assertThat(((Number) total.get("orders")).intValue()).isEqualTo(1);
    assertThat((BigDecimal) total.get("amount")).isEqualByComparingTo("40");
    assertThat(((Number) total.get("units")).intValue()).isEqualTo(3);
    List<?> ranking = (List<?>) report.get("ranking");
    assertThat(ranking).hasSize(1);
    Map<?, ?> first = (Map<?, ?>) ranking.get(0);
    assertThat((BigDecimal) first.get("amount")).isEqualByComparingTo("40");
    assertThat(((Number) first.get("orders")).intValue()).isEqualTo(1);
    List<?> daily = (List<?>) report.get("daily");
    assertThat(daily).hasSize(2);
    assertThat((BigDecimal) ((Map<?, ?>) daily.get(0)).get("amount")).isEqualByComparingTo("0");
  }

  @Test
  void rejectsInvalidInputsAndUnauthorizedAccess() {
    assertThatThrownBy(() -> service.create("ACID", input())).isInstanceOf(ResponseStatusException.class);
    Map<String, String> bad = input();
    bad.put("price", "-1");
    assertThatThrownBy(() -> service.create("j2ee", bad)).isInstanceOf(ResponseStatusException.class);
    bad.put("price", "1.001");
    assertThatThrownBy(() -> service.create("j2ee", bad)).isInstanceOf(ResponseStatusException.class);
    assertThatThrownBy(() -> service.period("j2ee", "2026-12-02", "2026-12-01"))
        .isInstanceOf(ResponseStatusException.class);
    assertThatThrownBy(() -> service.period("j2ee", "2020-01-01", "2026-01-01"))
        .isInstanceOf(ResponseStatusException.class);
    Map<String, Object> empty = service.report("j2ee", service.period("j2ee", "2020-01-01", "2020-01-01"), 1);
    assertThat((BigDecimal) ((Map<?, ?>) empty.get("totals")).get("amount")).isEqualByComparingTo("0");
  }

  @Test
  void auditFailureRollsBackProductAndVersion() {
    jdbc.execute("alter table admin_product_event add constraint reject_catalog_test check(reason <> 'ROLLBACK_TEST')");
    try {
      Map<String, String> m = edit();
      m.put("name", "바뀌면 안 됨");
      m.put("reason", "ROLLBACK_TEST");
      assertThatThrownBy(() -> service.update("j2ee", "FI-SW-01", m))
          .isInstanceOf(org.springframework.dao.DataAccessException.class);
      assertThat(service.product("j2ee", "FI-SW-01").get("name")).isEqualTo("Angelfish");
      assertThat(((Number) service.product("j2ee", "FI-SW-01").get("version")).longValue()).isZero();
    } finally {
      jdbc.execute("alter table admin_product_event drop constraint reject_catalog_test");
    }
  }

  @Test
  void concurrentEditorsCannotOverwriteEachOther() throws Exception {
    Map<String, String> m = edit();
    m.put("name", "동시 수정");
    ExecutorService pool = Executors.newFixedThreadPool(2);
    CyclicBarrier barrier = new CyclicBarrier(2);
    try {
      Callable<Boolean> call = () -> {
        barrier.await(10, TimeUnit.SECONDS);
        try {
          service.update("j2ee", "FI-SW-01", m);
          return true;
        } catch (ResponseStatusException e) {
          return false;
        }
      };
      Future<Boolean> a = pool.submit(call), b = pool.submit(call);
      assertThat(List.of(a.get(20, TimeUnit.SECONDS), b.get(20, TimeUnit.SECONDS))).containsExactlyInAnyOrder(true,
          false);
      assertThat(service.history("j2ee", "FI-SW-01")).hasSize(1);
    } finally {
      pool.shutdownNow();
    }
  }
}
