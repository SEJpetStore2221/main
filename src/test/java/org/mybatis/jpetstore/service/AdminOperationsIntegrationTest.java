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
@ContextConfiguration(classes = AdminOperationsIntegrationTest.Config.class)
class AdminOperationsIntegrationTest {
  @Configuration
  @EnableTransactionManagement
  @Import(MapperTestContext.class)
  static class Config {
    @Bean
    AdminAccessService access(AdminAccessMapper m) {
      return new AdminAccessService(m);
    }

    @Bean
    AdminOperationsService operations(AdminOperationsMapper m, AdminAccessService a) {
      return new AdminOperationsService(m, a);
    }
  }

  @Autowired
  AdminOperationsService service;
  @Autowired
  AdminOperationsMapper mapper;
  @Autowired
  OrderMapper orders;
  @Autowired
  AccountMapper accounts;
  @Autowired
  ItemMapper items;
  @Autowired
  JdbcTemplate jdbc;

  @BeforeEach
  void seed() {
    jdbc.update("insert into adminuser(userid) values ('j2ee') on conflict do nothing");
    jdbc.update("delete from admin_order_event");
    jdbc.update("delete from admin_inventory_event");
    jdbc.update("delete from lineitem where orderid=99101");
    jdbc.update("delete from orderstatus where orderid=99101");
    jdbc.update("delete from orders where orderid=99101");
    jdbc.update("update inventory set qty=20,version=0 where itemid='EST-1'");
    Order o = new Order();
    o.initOrder(accounts.getAccountByUsername("j2ee"), new Cart());
    o.setOrderId(99101);
    orders.insertOrder(o);
    orders.insertOrderStatus(o);
    jdbc.update("insert into lineitem(orderid,linenum,itemid,quantity,unitprice) values(99101,1,'EST-1',2,10)");
  }

  @Test
  void orderLifecycleAndCustomerRead() {
    assertThat(service.order("j2ee", 99101).getCreditCard()).isNull();
    service.changeOrder("j2ee", 99101, "P", "S", "발송 확인");
    assertThat(orders.getOrder(99101).getStatus()).isEqualTo("S");
    assertThatThrownBy(() -> service.changeOrder("j2ee", 99101, "P", "S", "중복 요청"))
        .isInstanceOf(ResponseStatusException.class);
    service.changeOrder("j2ee", 99101, "S", "D", "수령 확인");
    assertThat(service.orderHistory("j2ee", 99101)).hasSize(2);
    assertThat(orders.getOrder(99101).getStatusLabel()).isEqualTo("배송 완료");
    assertThatThrownBy(() -> service.changeOrder("j2ee", 99101, "D", "P", "되돌리기"))
        .isInstanceOf(ResponseStatusException.class);
  }

  @Test
  void inventoryDetectsCheckoutAndPreservesHistory() {
    service.changeStock("j2ee", "EST-1", 0, 30, "입고");
    assertThat(items.getInventoryQuantity("EST-1")).isEqualTo(30);
    items.updateInventoryQuantity(Map.of("itemId", "EST-1", "increment", 2));
    assertThatThrownBy(() -> service.changeStock("j2ee", "EST-1", 1, 40, "오래된 화면"))
        .isInstanceOf(ResponseStatusException.class);
    assertThat(items.getInventoryQuantity("EST-1")).isEqualTo(28);
    assertThat(service.stockHistory("j2ee", "EST-1")).hasSize(1);
    assertThatThrownBy(() -> service.changeStock("j2ee", "EST-1", 2, -1, "음수"))
        .isInstanceOf(ResponseStatusException.class);
  }

  @Test
  void filtersAuthorizationAndMissingItems() {
    assertThatThrownBy(() -> service.stock("ACID", "EST-1")).isInstanceOf(ResponseStatusException.class);
    assertThatThrownBy(() -> service.changeOrder("ACID", 99101, "P", "S", "발송"))
        .isInstanceOf(ResponseStatusException.class);
    assertThatThrownBy(() -> service.stock("j2ee", "missing")).isInstanceOf(ResponseStatusException.class);
    assertThatThrownBy(() -> service.filter("j2ee", true, "ALL", "", "NEW", "2026-12-02", "2026-01-01"))
        .isInstanceOf(ResponseStatusException.class);
    Map<String, Object> f = service.filter("j2ee", true, "P", "99101", "NEW", "", "");
    assertThat(service.count(true, f)).isEqualTo(1);
    assertThat(service.list(true, f, 1)).hasSize(1);
    Map<String, Object> stock = service.filter("j2ee", false, "ALL", "EST-1", "LOW", "", "");
    assertThat(service.count(false, stock)).isPositive();
    assertThat(service.list(false, stock, 1)).isNotEmpty();
    assertThat(service.lines("j2ee", 99101)).hasSize(1);
  }

  @Test
  void auditFailureRollsBackBothMutations() {
    jdbc.execute("alter table admin_inventory_event add constraint reject_test_stock check(reason <> 'ROLLBACK_TEST')");
    jdbc.execute("alter table admin_order_event add constraint reject_test_order check(reason <> 'ROLLBACK_TEST')");
    try {
      assertThatThrownBy(() -> service.changeStock("j2ee", "EST-1", 0, 40, "ROLLBACK_TEST"))
          .isInstanceOf(org.springframework.dao.DataAccessException.class);
      assertThat(items.getInventoryQuantity("EST-1")).isEqualTo(20);
      assertThat(((Number) service.stock("j2ee", "EST-1").get("version")).longValue()).isZero();
      assertThatThrownBy(() -> service.changeOrder("j2ee", 99101, "P", "S", "ROLLBACK_TEST"))
          .isInstanceOf(org.springframework.dao.DataAccessException.class);
      assertThat(orders.getOrder(99101).getStatus()).isEqualTo("P");
      assertThat(service.stockHistory("j2ee", "EST-1")).isEmpty();
      assertThat(service.orderHistory("j2ee", 99101)).isEmpty();
    } finally {
      jdbc.execute("alter table admin_inventory_event drop constraint reject_test_stock");
      jdbc.execute("alter table admin_order_event drop constraint reject_test_order");
    }
  }

  @Test
  void simultaneousStockChangesHaveOneWinner() throws Exception {
    ExecutorService pool = Executors.newFixedThreadPool(2);
    CyclicBarrier barrier = new CyclicBarrier(2);
    try {
      Callable<Boolean> update = () -> {
        barrier.await(10, TimeUnit.SECONDS);
        try {
          service.changeStock("j2ee", "EST-1", 0, 25, "동시 조정");
          return true;
        } catch (ResponseStatusException e) {
          return false;
        }
      };
      Future<Boolean> a = pool.submit(update), b = pool.submit(update);
      assertThat(List.of(a.get(20, TimeUnit.SECONDS), b.get(20, TimeUnit.SECONDS))).containsExactlyInAnyOrder(true,
          false);
      assertThat(service.stockHistory("j2ee", "EST-1")).hasSize(1);
    } finally {
      pool.shutdownNow();
    }
  }

  @Test
  void simultaneousOrderChangesHaveOneWinner() throws Exception {
    ExecutorService pool = Executors.newFixedThreadPool(2);
    CyclicBarrier barrier = new CyclicBarrier(2);
    try {
      Callable<Boolean> update = () -> {
        barrier.await(10, TimeUnit.SECONDS);
        try {
          service.changeOrder("j2ee", 99101, "P", "S", "동시 처리");
          return true;
        } catch (ResponseStatusException e) {
          return false;
        }
      };
      Future<Boolean> a = pool.submit(update), b = pool.submit(update);
      assertThat(List.of(a.get(20, TimeUnit.SECONDS), b.get(20, TimeUnit.SECONDS))).containsExactlyInAnyOrder(true,
          false);
      assertThat(service.orderHistory("j2ee", 99101)).hasSize(1);
    } finally {
      pool.shutdownNow();
    }
  }
}
