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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mybatis.jpetstore.domain.*;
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
@ContextConfiguration(classes = AdminFlowIntegrationTest.Config.class)
class AdminFlowIntegrationTest {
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
    AdminQuizService moderation(AdminQuizMapper m, AdminAccessService a) {
      return new AdminQuizService(m, a);
    }

    @Bean
    AdminReviewService reviews(AdminReviewMapper m, AdminAccessService a) {
      return new AdminReviewService(m, a);
    }

    @Bean
    ReviewQuizCandidateService intake(AdminQuizMapper m) {
      return new ReviewQuizCandidateService(m);
    }

    @Bean
    ReviewQuizWriter writer() {
      return org.mockito.Mockito.mock(ReviewQuizWriter.class);
    }

    @Bean
    ReviewQuizGenerationService generator(ReviewMapper reviews, ReviewQuizWriter writer,
        ReviewQuizCandidateService candidates) {
      return new ReviewQuizGenerationService(reviews, writer, candidates);
    }

    @Bean
    QuizService quiz(QuizMapper q, QuizResultMapper r) {
      return new QuizService(q, r);
    }

    @Bean
    OrderService orders(ItemMapper i, OrderMapper o, SequenceMapper s, LineItemMapper l) {
      return new OrderService(i, o, s, l);
    }

    @Bean
    AdminOperationsService operations(AdminOperationsMapper m, AdminAccessService a) {
      return new AdminOperationsService(m, a);
    }
  }

  @Autowired
  JdbcTemplate db;
  @Autowired
  AdminCatalogService catalog;
  @Autowired
  AdminQuizService moderation;
  @Autowired
  AdminReviewService reviews;
  @Autowired
  ReviewQuizCandidateService intake;
  @Autowired
  ReviewQuizGenerationService generation;
  @Autowired
  ReviewQuizWriter writer;
  @Autowired
  QuizService quizzes;
  @Autowired
  OrderService orders;
  @Autowired
  AdminOperationsService operations;
  @Autowired
  ItemMapper items;
  @Autowired
  AccountMapper accounts;
  @Autowired
  AdminQuizMapper candidates;

  @BeforeEach
  void seed() {
    org.mockito.Mockito.reset(writer);
    org.mockito.Mockito
        .when(writer.write(org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.anyList()))
        .thenAnswer(call -> {
          List<Review> sent = call.getArgument(1);
          return Optional.of(new QuizDraft("후기에서 확인한 사육 조건은?", "조건 A", "조건 B", "조건 C", "조건 D", 1, "승인된 후기 근거 설명",
              sent.stream().map(Review::getReviewId).toList()));
        });
    db.update("insert into adminuser(userid) values('j2ee') on conflict do nothing");
    for (String table : List.of("quiz_result", "admin_inventory_event", "admin_order_event", "lineitem", "orderstatus",
        "orders", "review_ai_quiz_publication", "quiz_moderation", "review_ai_quiz_source", "review_ai_quiz",
        "review_moderation", "admin_product_event"))
      db.update("delete from " + table);
    db.update("delete from review where reviewid>=9000");
    db.update("delete from quiz where origin='REVIEW_AI' or productid='SAFE-P'");
    db.update("delete from inventory where itemid='SAFE-I'");
    db.update("delete from item where itemid='SAFE-I'");
    db.update("delete from product where productid='SAFE-P'");
    db.update(
        "update product set name='Angelfish',descn='Original fish information',active=true,version=0,content_version=0,quiz_review_required=false where productid='FI-SW-01'");
    db.update("update item set listprice=16.50,attr1='Large' where itemid='EST-1'");
    db.update("update inventory set qty=20,version=0 where itemid in ('EST-1','EST-2')");
    for (int n = 0; n < 10; n++) {
      String user = "flow" + n;
      db.update(
          "insert into account(userid,email,firstname,lastname,status,addr1,addr2,city,state,zip,country,phone) select ?,email,firstname,lastname,status,addr1,addr2,city,state,zip,country,phone from account where userid='j2ee' on conflict do nothing",
          user);
      db.update("insert into review(reviewid,productid,userid,star,content) values(?,'FI-SW-01',?,5,?)", 9000 + n, user,
          "care evidence " + n);
    }
  }

  Map<String, String> edit() {
    Map<String, Object> p = catalog.product("j2ee", "FI-SW-01");
    Map<String, String> m = new HashMap<>();
    for (String k : List.of("name", "category", "description", "active", "version"))
      m.put(k, String.valueOf(p.get(k)));
    m.put("reason", "연동 테스트");
    return m;
  }

  Order order(int count) {
    Cart cart = new Cart();
    cart.addItem(items.getItem("EST-1"), true);
    cart.setQuantityByItemId("EST-1", count);
    Order o = new Order();
    o.initOrder(accounts.getAccountByUsername("j2ee"), cart);
    return o;
  }

  List<QuizResult> results(List<Quiz> quiz) {
    return quiz.stream().map(q -> new QuizResult(0, q, List.of())).toList();
  }

  ReviewQuizCandidate candidate() {
    ReviewQuizCandidate q = new ReviewQuizCandidate();
    q.setProductId("FI-SW-01");
    q.setQuestion("후기에서 확인한 사육 조건은?");
    q.setChoice1("조건 A");
    q.setChoice2("조건 B");
    q.setChoice3("조건 C");
    q.setChoice4("조건 D");
    q.setAnswer(1);
    q.setExplanation("승인된 후기 근거 설명");
    return q;
  }

  int approvedCandidate() {
    for (int n = 0; n < 10; n++)
      reviews.moderate("j2ee", 9000 + n, 1, "", 0);
    assertThat(generation.generate()).isEqualTo(1);
    int id = db.queryForObject("select max(candidateid) from review_ai_quiz", Integer.class);
    moderation.moderate("j2ee", id, 1, "", 0);
    return id;
  }

  @Test
  void newProductRequiresThreeCompleteBaseQuizzes() {
    Map<String, String> p = new HashMap<>(Map.of("id", "SAFE-P", "itemId", "SAFE-I", "name", "안전 판매 상품", "category",
        "FISH", "description", "설명", "active", "false", "label", "기본", "price", "5", "qty", "1", "reason", "등록"));
    catalog.create("j2ee", p);
    Map<String, String> change = new HashMap<>(p);
    change.put("version", "0");
    change.put("active", "true");
    assertThatThrownBy(() -> catalog.update("j2ee", "SAFE-P", change)).isInstanceOf(ResponseStatusException.class);
    for (int n = 1; n <= 3; n++)
      db.update(
          "insert into quiz(quizid,productid,question,choice1,choice2,choice3,choice4,answer,explanation) values(?,'SAFE-P',?,'A','B','C','D',1,'설명')",
          99000 + n, n == 3 ? "" : "문제 " + n);
    assertThatThrownBy(() -> catalog.update("j2ee", "SAFE-P", change)).isInstanceOf(ResponseStatusException.class);
    db.update("update quiz set question='세 번째 정상 문제' where quizid=99003");
    catalog.update("j2ee", "SAFE-P", change);
    assertThat(catalog.product("j2ee", "SAFE-P").get("active")).isEqualTo(true);
  }

  @Test
  void approvedReviewBatchAndCandidateApprovalReachTheUserQuiz() {
    int threshold = ReviewQuizGenerationService.MIN_REVIEWS;
    for (int n = 0; n < threshold - 1; n++)
      reviews.moderate("j2ee", 9000 + n, 1, "", 0);
    assertThat(generation.generate()).isZero();
    reviews.moderate("j2ee", 9000 + threshold - 1, 1, "", 0);
    assertThat(generation.generate()).isEqualTo(1);
    int id = db.queryForObject("select max(candidateid) from review_ai_quiz", Integer.class);
    assertThat(quizzes.createQuiz(List.of("FI-SW-01"))).hasSize(3);
    moderation.moderate("j2ee", id, 1, "", 0);
    List<Quiz> picked = quizzes.createQuiz(List.of("FI-SW-01"));
    assertThat(picked).hasSize(4);
    assertThat(candidates.getEligiblePublishedQuizIds("FI-SW-01")).hasSize(1);
    assertThat(generation.generate()).isZero();
    moderation.moderate("j2ee", id, 0, "근거 재확인", 1);
    assertThat(quizzes.createQuiz(List.of("FI-SW-01"))).hasSize(3);
    assertThatThrownBy(() -> orders.placeOrder(order(1), results(picked))).isInstanceOf(ResponseStatusException.class);
    assertThat(db.queryForObject("select count(*) from orders", Integer.class)).isZero();
    assertThat(items.getInventoryQuantity("EST-1")).isEqualTo(20);
    assertThat(db.queryForObject("select count(*) from admin_inventory_event", Integer.class)).isZero();
  }

  @Test
  void sourceAndProductChangesRemoveOldApprovalUntilReview() {
    int id = approvedCandidate();
    assertThat(quizzes.createQuiz(List.of("FI-SW-01"))).hasSize(4);
    Map<String, String> change = edit();
    change.put("description", "변경된 사육 안내");
    catalog.update("j2ee", "FI-SW-01", change);
    assertThat(catalog.product("j2ee", "FI-SW-01").get("active")).isEqualTo(false);
    assertThat(candidates.getEligiblePublishedQuizIds("FI-SW-01")).isEmpty();
    Map<String, String> reopen = edit();
    reopen.put("active", "true");
    assertThatThrownBy(() -> catalog.update("j2ee", "FI-SW-01", reopen)).isInstanceOf(ResponseStatusException.class);
    reopen.put("baseReviewed", "true");
    catalog.update("j2ee", "FI-SW-01", reopen);
    moderation.moderate("j2ee", id, 1, "", 1);
    assertThat(quizzes.createQuiz(List.of("FI-SW-01"))).hasSize(4);
    reviews.moderate("j2ee", 9000, 0, "근거 부적절", 1);
    assertThat(quizzes.createQuiz(List.of("FI-SW-01"))).hasSize(3);
  }

  @Test
  void concurrentOrdersForLastUnitHaveOneWinner() throws Exception {
    db.update("update inventory set qty=1 where itemid='EST-1'");
    List<Quiz> quiz = quizzes.createQuiz(List.of("FI-SW-01"));
    ExecutorService pool = Executors.newFixedThreadPool(2);
    CyclicBarrier barrier = new CyclicBarrier(2);
    try {
      Callable<Boolean> buy = () -> {
        Order o = order(1);
        barrier.await(10, TimeUnit.SECONDS);
        try {
          orders.placeOrder(o, results(quiz));
          return true;
        } catch (ResponseStatusException e) {
          return false;
        }
      };
      Future<Boolean> a = pool.submit(buy), b = pool.submit(buy);
      assertThat(List.of(a.get(30, TimeUnit.SECONDS), b.get(30, TimeUnit.SECONDS))).containsExactlyInAnyOrder(true,
          false);
      assertThat(items.getInventoryQuantity("EST-1")).isZero();
      assertThat(db.queryForObject("select count(*) from orders", Integer.class)).isEqualTo(1);
      assertThat(
          db.queryForObject("select count(*) from admin_inventory_event where event_type='ORDER'", Integer.class))
              .isEqualTo(1);
      assertThat(db.queryForObject("select count(*) from quiz_result", Integer.class)).isEqualTo(3);
    } finally {
      pool.shutdownNow();
    }
  }

  @Test
  void resultSaveFailureRollsBackOrderStockLedgerAndSequence() {
    List<Quiz> quiz = quizzes.createQuiz(List.of("FI-SW-01"));
    int sequence = db.queryForObject("select nextid from sequence where name='ordernum'", Integer.class);
    db.execute("alter table quiz_result add constraint reject_flow_result check(orderid<0)");
    try {
      assertThatThrownBy(() -> orders.placeOrder(order(1), results(quiz)))
          .isInstanceOf(org.springframework.dao.DataAccessException.class);
      assertThat(items.getInventoryQuantity("EST-1")).isEqualTo(20);
      assertThat(db.queryForObject("select count(*) from orders", Integer.class)).isZero();
      assertThat(db.queryForObject("select count(*) from admin_inventory_event", Integer.class)).isZero();
      assertThat(db.queryForObject("select nextid from sequence where name='ordernum'", Integer.class))
          .isEqualTo(sequence);
    } finally {
      db.execute("alter table quiz_result drop constraint reject_flow_result");
    }
  }

  @Test
  void purchaseSnapshotsAndReportRemainConsistentAfterRenaming() {
    List<Quiz> quiz = quizzes.createQuiz(List.of("FI-SW-01"));
    Order o = order(2);
    orders.placeOrder(o, results(quiz));
    Map<String, String> rename = edit();
    rename.put("name", "새 상품명");
    catalog.update("j2ee", "FI-SW-01", rename);
    long version = ((Number) catalog.product("j2ee", "FI-SW-01").get("version")).longValue();
    catalog.option("j2ee", "FI-SW-01", "EST-1",
        Map.of("version", Long.toString(version), "price", "50", "label", "새 옵션명", "reason", "수정"), false);
    Order past = orders.getOrder(o.getOrderId());
    assertThat(past.getLineItems().get(0).getProductNameSnapshot()).isEqualTo("Angelfish");
    assertThat(past.getLineItems().get(0).getOptionNameSnapshot()).isEqualTo("Large");
    assertThat(past.getTotalPrice()).isEqualByComparingTo("33.00");
    db.update("update quiz set question='변경된 문제' where quizid=?", quiz.get(0).getQuizId());
    assertThat(quizzes.getQuizResultList("j2ee", o.getOrderId(), "FI-SW-01"))
        .filteredOn(result -> result.getQuizId() == quiz.get(0).getQuizId()).singleElement()
        .satisfies(result -> assertThat(result.getQuestion()).isEqualTo(quiz.get(0).getQuestion()));
    String day = o.getOrderDate().toLocalDate().toString();
    Map<String, Object> report = catalog.report("j2ee", catalog.period("j2ee", day, day), 1);
    Map<String, Object> summary = operations.orderSummary(operations.filter("j2ee", true, "ALL", "", "NEW", day, day));
    assertThat((BigDecimal) summary.get("amount"))
        .isEqualByComparingTo((BigDecimal) ((Map<?, ?>) report.get("totals")).get("amount"));
    assertThat(operations.stockHistory("j2ee", "EST-1").get(0).get("orderId")).isEqualTo(o.getOrderId());
  }

  @Test
  void insufficientSecondItemNeverPartiallyDecrementsFirstItem() {
    db.update("update inventory set qty=0 where itemid='EST-2'");
    Cart cart = new Cart();
    cart.addItem(items.getItem("EST-1"), true);
    cart.addItem(items.getItem("EST-2"), true);
    Order o = new Order();
    o.initOrder(accounts.getAccountByUsername("j2ee"), cart);
    assertThatThrownBy(() -> orders.placeOrder(o, results(quizzes.createQuiz(List.of("FI-SW-01")))))
        .isInstanceOf(ResponseStatusException.class);
    assertThat(items.getInventoryQuantity("EST-1")).isEqualTo(20);
    assertThat(db.queryForObject("select count(*) from orders", Integer.class)).isZero();
    assertThat(db.queryForObject("select count(*) from admin_inventory_event", Integer.class)).isZero();
  }

  @Test
  void oversizedOrderAmountIsRejectedBeforeAnyDatabaseWrite() {
    db.update("update item set listprice=99999999.99 where itemid='EST-1'");
    Order excessive = order(2);
    List<QuizResult> solved = results(quizzes.createQuiz(List.of("FI-SW-01")));
    int nextId = db.queryForObject("select nextid from sequence where name='ordernum'", Integer.class);
    assertThatThrownBy(() -> orders.placeOrder(excessive, solved)).isInstanceOf(ResponseStatusException.class)
        .hasMessageContaining("주문 총액");
    assertThat(items.getInventoryQuantity("EST-1")).isEqualTo(20);
    assertThat(db.queryForObject("select count(*) from orders", Integer.class)).isZero();
    assertThat(db.queryForObject("select count(*) from admin_inventory_event", Integer.class)).isZero();
    assertThat(db.queryForObject("select nextid from sequence where name='ordernum'", Integer.class)).isEqualTo(nextId);
  }

}
