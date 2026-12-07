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

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import javax.servlet.http.HttpSession;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mybatis.jpetstore.domain.Cart;
import org.mybatis.jpetstore.domain.Item;
import org.mybatis.jpetstore.domain.Product;
import org.mybatis.jpetstore.domain.Quiz;
import org.mybatis.jpetstore.domain.QuizResult;
import org.mybatis.jpetstore.service.InvalidCheckoutQuizException;
import org.mybatis.jpetstore.service.OrderService;
import org.mybatis.jpetstore.service.QuizService;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.ui.Model;

/**
 * The Class OrderControllerTest.
 */
@ExtendWith(MockitoExtension.class)
class OrderControllerTest {

  /** The order service. */
  @Mock
  private OrderService orderService;

  /** The quiz service. */
  @Mock
  private QuizService quizService;

  /** The order controller. */
  @InjectMocks
  private OrderController orderController;

  /**
   * List orders without auth returns error.
   */
  @Test
  void listOrdersWithoutAuthReturnsError() {
    HttpSession session = mock(HttpSession.class);
    Model model = new ExtendedModelMap();
    when(session.getAttribute("accountBean")).thenReturn(null);

    String view = orderController.listOrders(session, model);

    assertThat(view).isEqualTo("common/Error");
    assertThat(model.asMap()).containsKey("message");
  }

  /**
   * New order form without auth redirects.
   */
  @Test
  void newOrderFormWithoutAuthRedirects() {
    HttpSession session = mock(HttpSession.class);
    Model model = new ExtendedModelMap();
    when(session.getAttribute("accountBean")).thenReturn(null);
    when(session.getAttribute("cart")).thenReturn(new Cart());

    String view = orderController.newOrderForm(session, model);

    assertThat(view).isEqualTo("redirect:/account");
  }

  /**
   * New order form with auth and cart returns new order view.
   */
  @Test
  void emptyQuizDoesNotAllowCheckout() {
    HttpSession session = mock(HttpSession.class);
    Model model = new ExtendedModelMap();

    org.mybatis.jpetstore.domain.Account account = new org.mybatis.jpetstore.domain.Account();
    account.setUsername("j2ee");
    account.setFirstName("ABC");
    account.setLastName("Banner");
    account.setAddress1("901 San Antonio Road");
    account.setAddress2("MS UCUP02-207");
    account.setCity("Palo Alto");
    account.setState("CA");
    account.setZip("94303");
    account.setCountry("USA");
    AccountController.AccountSession accountSession = new AccountController.AccountSession(account, List.of(), true);
    when(session.getAttribute("accountBean")).thenReturn(accountSession);

    Cart cart = new Cart();
    when(session.getAttribute("cart")).thenReturn(cart);
    // An empty quiz is not a completed purchase requirement.
    when(session.getAttribute(QuizController.QUIZ_SESSION))
        .thenReturn(new QuizController.QuizSession(List.of(), List.of()));

    String view = orderController.newOrderForm(session, model);

    assertThat(view).isEqualTo("redirect:/quiz");
    verify(orderService, never()).insertOrder(any());
  }

  /**
   * List orders with auth returns order list.
   */
  @Test
  void newOrderFormWithoutPassedQuizRedirectsToQuiz() {
    HttpSession session = mock(HttpSession.class);
    Model model = new ExtendedModelMap();
    org.mybatis.jpetstore.domain.Account account = new org.mybatis.jpetstore.domain.Account();
    account.setUsername("j2ee");
    AccountController.AccountSession accountSession = new AccountController.AccountSession(account, List.of(), true);
    when(session.getAttribute("accountBean")).thenReturn(accountSession);
    when(session.getAttribute("cart")).thenReturn(new Cart());
    when(session.getAttribute(QuizController.QUIZ_SESSION)).thenReturn(null);

    String view = orderController.newOrderForm(session, model);

    assertThat(view).isEqualTo("redirect:/quiz");
    assertThat(model.asMap()).doesNotContainKey("order");
  }

  @Test
  void listOrdersWithAuthReturnsOrderList() {
    HttpSession session = mock(HttpSession.class);
    Model model = new ExtendedModelMap();
    org.mybatis.jpetstore.domain.Account account = new org.mybatis.jpetstore.domain.Account();
    account.setUsername("j2ee");
    AccountController.AccountSession accountSession = new AccountController.AccountSession(account, List.of(), true);
    when(session.getAttribute("accountBean")).thenReturn(accountSession);
    when(orderService.getOrdersByUsername("j2ee")).thenReturn(List.of());

    String view = orderController.listOrders(session, model);

    assertThat(view).isEqualTo("order/ListOrders");
    assertThat(model.asMap()).containsKey("orderList");
  }

  /**
   * Confirm order uses billing address from session.
   */
  @Test
  void confirmOrderUsesBillingAddressFromSession() {
    // When the ConfirmOrder form is submitted it only posts confirmed=true.
    // The @ModelAttribute Order is therefore all-null. The controller must use
    // the session order (which has the full billing address) and must NOT
    // overwrite it with the null-filled model attribute.
    HttpSession session = mock(HttpSession.class);
    Model model = new ExtendedModelMap();

    org.mybatis.jpetstore.domain.Order sessionOrder = new org.mybatis.jpetstore.domain.Order();
    sessionOrder.setBillAddress1("901 San Antonio Road");
    sessionOrder.setBillCity("Palo Alto");
    sessionOrder.setBillState("CA");
    sessionOrder.setBillZip("94303");
    sessionOrder.setBillCountry("USA");
    sessionOrder.setBillToFirstName("ABC");
    sessionOrder.setBillToLastName("Banner");
    sessionOrder.setCreditCard("999 9999 9999 9999");
    sessionOrder.setExpiryDate("12/03");
    sessionOrder.setCardType("Visa");

    prepareConfirmation(session, sessionOrder);
    when(session.getAttribute("order")).thenReturn(sessionOrder);

    // Simulate ConfirmOrder POST: empty @ModelAttribute (all fields null), confirmed=true
    org.mybatis.jpetstore.domain.Order emptyOrder = new org.mybatis.jpetstore.domain.Order();
    String view = orderController.newOrder(emptyOrder, false, true, session, model);

    assertThat(view).isEqualTo("order/ViewOrder");
    assertThat(model.asMap()).containsEntry("message", "Thank you, your order has been submitted.");

    // Verify insertOrder was called exactly once
    verify(orderService, times(1)).placeOrder(any(org.mybatis.jpetstore.domain.Order.class), anyList());

    // The session order must NOT have been overwritten with null
    assertThat(sessionOrder.getBillAddress1()).isEqualTo("901 San Antonio Road");
    assertThat(sessionOrder.getBillCity()).isEqualTo("Palo Alto");
  }

  /**
   * Shipping form submission does not overwrite billing fields.
   */
  @Test
  void shippingFormSubmissionDoesNotOverwriteBillingFields() {
    // ShippingForm only posts shipping fields (shipToFirstName etc.) + confirmed=false.
    // The billing/payment fields in @ModelAttribute Order are null (not in the form).
    // The controller must NOT overwrite the billing address stored in the session
    // with these null values, or the subsequent insertOrder will fail with a
    // NOT NULL constraint violation on BILLADDR1.
    HttpSession session = mock(HttpSession.class);
    Model model = new ExtendedModelMap();

    org.mybatis.jpetstore.domain.Order sessionOrder = new org.mybatis.jpetstore.domain.Order();
    sessionOrder.setBillAddress1("901 San Antonio Road");
    sessionOrder.setBillCity("Palo Alto");
    sessionOrder.setBillState("CA");
    sessionOrder.setBillZip("94303");
    sessionOrder.setBillCountry("USA");
    sessionOrder.setBillToFirstName("ABC");
    sessionOrder.setBillToLastName("Banner");
    sessionOrder.setCreditCard("999 9999 9999 9999");
    sessionOrder.setExpiryDate("12/03");
    sessionOrder.setCardType("Visa");

    when(session.getAttribute("order")).thenReturn(sessionOrder);

    // Simulate ShippingForm POST: only shipping fields present, billing all null
    org.mybatis.jpetstore.domain.Order shippingFormOrder = new org.mybatis.jpetstore.domain.Order();
    shippingFormOrder.setShipToFirstName("ABC");
    shippingFormOrder.setShipToLastName("Banner");
    shippingFormOrder.setShipAddress1("901 San Antonio Road");
    shippingFormOrder.setShipAddress2("MS UCUP02-207");
    shippingFormOrder.setShipCity("Palo Alto");
    shippingFormOrder.setShipState("CA");
    shippingFormOrder.setShipZip("94303");
    shippingFormOrder.setShipCountry("USA");
    // billing/payment fields left null (not submitted by ShippingForm)

    String view = orderController.newOrder(shippingFormOrder, false, false, session, model);

    assertThat(view).isEqualTo("order/ConfirmOrder");

    // Billing fields in the session order must still have their original values
    assertThat(sessionOrder.getBillAddress1()).isEqualTo("901 San Antonio Road");
    assertThat(sessionOrder.getBillCity()).isEqualTo("Palo Alto");
    assertThat(sessionOrder.getCreditCard()).isEqualTo("999 9999 9999 9999");
    assertThat(sessionOrder.getCardType()).isEqualTo("Visa");

    // Shipping fields must have been updated from the form
    assertThat(sessionOrder.getShipAddress2()).isEqualTo("MS UCUP02-207");
  }

  /**
   * View order without auth redirects.
   */
  @Test
  void viewOrderWithoutAuthRedirects() {
    HttpSession session = mock(HttpSession.class);
    Model model = new ExtendedModelMap();
    when(session.getAttribute("accountBean")).thenReturn(null);

    String view = orderController.viewOrder(1, session, model, new MockHttpServletResponse());

    assertThat(view).isEqualTo("redirect:/account");
  }

  /**
   * View order with auth and matching username returns view order.
   */
  @Test
  void viewOrderWithAuthAndMatchingUsernameReturnsViewOrder() {
    HttpSession session = mock(HttpSession.class);
    Model model = new ExtendedModelMap();
    org.mybatis.jpetstore.domain.Account account = new org.mybatis.jpetstore.domain.Account();
    account.setUsername("j2ee");
    AccountController.AccountSession accountSession = new AccountController.AccountSession(account, List.of(), true);
    when(session.getAttribute("accountBean")).thenReturn(accountSession);

    org.mybatis.jpetstore.domain.Order order = new org.mybatis.jpetstore.domain.Order();
    order.setUsername("j2ee");
    when(orderService.getOrder(1)).thenReturn(order);

    String view = orderController.viewOrder(1, session, model, new MockHttpServletResponse());

    assertThat(view).isEqualTo("order/ViewOrder");
    assertThat(model.asMap()).containsEntry("order", order);
  }

  /**
   * View order with auth but different username returns error.
   */
  @Test
  void viewOrderWithAuthButDifferentUsernameReturnsError() {
    HttpSession session = mock(HttpSession.class);
    Model model = new ExtendedModelMap();
    org.mybatis.jpetstore.domain.Account account = new org.mybatis.jpetstore.domain.Account();
    account.setUsername("j2ee");
    AccountController.AccountSession accountSession = new AccountController.AccountSession(account, List.of(), true);
    when(session.getAttribute("accountBean")).thenReturn(accountSession);

    org.mybatis.jpetstore.domain.Order order = new org.mybatis.jpetstore.domain.Order();
    order.setUsername("someoneelse");
    when(orderService.getOrder(1)).thenReturn(order);

    MockHttpServletResponse response = new MockHttpServletResponse();
    String view = orderController.viewOrder(1, session, model, response);

    assertThat(view).isEqualTo("common/Error");
    assertThat(response.getStatus()).isEqualTo(404);
    assertThat(model.asMap()).containsEntry("message", OrderController.ORDER_NOT_FOUND_MESSAGE);
  }

  /**
   * 없는 주문번호는 500 대신 404 와 남의 주문과 같은 문구를 돌려준다.
   */
  @Test
  void viewOrderWithUnknownOrderIdReturnsNotFound() {
    HttpSession session = mock(HttpSession.class);
    Model model = new ExtendedModelMap();
    org.mybatis.jpetstore.domain.Account account = new org.mybatis.jpetstore.domain.Account();
    account.setUsername("j2ee");
    AccountController.AccountSession accountSession = new AccountController.AccountSession(account, List.of(), true);
    when(session.getAttribute("accountBean")).thenReturn(accountSession);
    when(orderService.getOrder(999999)).thenReturn(null);

    MockHttpServletResponse response = new MockHttpServletResponse();
    String view = orderController.viewOrder(999999, session, model, response);

    assertThat(view).isEqualTo("common/Error");
    assertThat(response.getStatus()).isEqualTo(404);
    assertThat(model.asMap()).containsEntry("message", OrderController.ORDER_NOT_FOUND_MESSAGE);
  }

  /**
   * Confirming an order saves the passed quiz results with the new order id.
   */
  @Test
  void confirmOrderSavesQuizResultsWithOrderId() {
    MockHttpSession session = new MockHttpSession();
    Product product = new Product();
    product.setProductId("K9-BD-01");
    Item item = new Item();
    item.setItemId("EST-6");
    item.setProduct(product);
    Cart cart = new Cart();
    cart.addItem(item, true);
    session.setAttribute("cart", cart);

    QuizController.QuizSession quizSession = new QuizController.QuizSession(List.of("K9-BD-01"), "j2ee",
        List.of(quiz(41), quiz(45)));
    quizSession.getQuestions().get(0).choose(1); // wrong first
    quizSession.getQuestions().get(0).choose(2);
    quizSession.getQuestions().get(1).choose(2);
    session.setAttribute(QuizController.QUIZ_SESSION, quizSession);
    org.mybatis.jpetstore.domain.Order pending = new org.mybatis.jpetstore.domain.Order();
    pending.setUsername("j2ee");
    session.setAttribute("order", pending);
    org.mybatis.jpetstore.domain.Account buyer = new org.mybatis.jpetstore.domain.Account();
    buyer.setUsername("j2ee");
    session.setAttribute("accountBean", new AccountController.AccountSession(buyer, List.of(), true));
    doAnswer(invocation -> {
      ((org.mybatis.jpetstore.domain.Order) invocation.getArgument(0)).setOrderId(1000);
      List<QuizResult> results = invocation.getArgument(1);
      results.forEach(result -> result.setOrderId(1000));
      return null;
    }).when(orderService).placeOrder(any(org.mybatis.jpetstore.domain.Order.class), anyList());

    String view = orderController.newOrder(new org.mybatis.jpetstore.domain.Order(), false, true, session,
        new ExtendedModelMap());

    assertThat(view).isEqualTo("order/ViewOrder");
    @SuppressWarnings("unchecked")
    ArgumentCaptor<List<QuizResult>> captor = ArgumentCaptor.forClass(List.class);
    verify(orderService).placeOrder(any(org.mybatis.jpetstore.domain.Order.class), captor.capture());
    assertThat(captor.getValue()).extracting(QuizResult::getOrderId).containsExactly(1000, 1000);
    assertThat(captor.getValue()).extracting(QuizResult::getWrongChoices).containsExactly("1", "");
    assertThat(session.getAttribute(QuizController.QUIZ_SESSION)).isNull();
  }

  private void prepareConfirmation(HttpSession session, org.mybatis.jpetstore.domain.Order order) {
    Product product = new Product();
    product.setProductId("K9-BD-01");
    Item item = new Item();
    item.setItemId("EST-6");
    item.setProduct(product);
    item.setListPrice(java.math.BigDecimal.TEN);
    Cart cart = new Cart();
    cart.addItem(item, true);
    QuizController.QuizSession questions = new QuizController.QuizSession(List.of("K9-BD-01"), "j2ee",
        List.of(quiz(41), quiz(45), quiz(46)));
    questions.getQuestions().forEach(q -> q.choose(2));
    org.mybatis.jpetstore.domain.Account account = new org.mybatis.jpetstore.domain.Account();
    account.setUsername("j2ee");
    order.setUsername("j2ee");
    when(session.getAttribute("accountBean"))
        .thenReturn(new AccountController.AccountSession(account, List.of(), true));
    when(session.getAttribute("cart")).thenReturn(cart);
    when(session.getAttribute(QuizController.QUIZ_SESSION)).thenReturn(questions);
  }

  private static Quiz quiz(int quizId) {
    Quiz quiz = new Quiz();
    quiz.setQuizId(quizId);
    quiz.setProductId("K9-BD-01");
    quiz.setChoice1("a");
    quiz.setChoice2("b");
    quiz.setChoice3("c");
    quiz.setChoice4("d");
    quiz.setAnswer(2);
    return quiz;
  }

  @Test
  void missingOrderReturns404WithoutDisclosingDetails() {
    MockHttpSession session = new MockHttpSession();
    org.mybatis.jpetstore.domain.Account account = new org.mybatis.jpetstore.domain.Account();
    account.setUsername("j2ee");
    session.setAttribute("accountBean", new AccountController.AccountSession(account, List.of(), true));
    MockHttpServletResponse response = new MockHttpServletResponse();
    ExtendedModelMap model = new ExtendedModelMap();
    assertThat(orderController.viewOrder(99999999, session, model, response)).isEqualTo("common/Error");
    assertThat(response.getStatus()).isEqualTo(404);
    assertThat(model).containsEntry("message", "주문을 찾을 수 없습니다.").doesNotContainKey("order");
  }

  @Test
  void stockConflictPreservesQuizForRetry() {
    checkRetry("재고가 부족합니다.");
  }

  @Test
  void priceConflictPreservesQuizForRetry() {
    checkRetry("상품 가격이 변경되었습니다.");
  }

  private void checkRetry(String reason) {
    HttpSession session = mock(HttpSession.class);
    org.mybatis.jpetstore.domain.Order pending = new org.mybatis.jpetstore.domain.Order();
    prepareConfirmation(session, pending);
    when(session.getAttribute("order")).thenReturn(pending);
    org.mockito.Mockito
        .doThrow(new org.springframework.web.server.ResponseStatusException(
            org.springframework.http.HttpStatus.CONFLICT, reason))
        .doNothing().when(orderService).placeOrder(any(), anyList());
    ExtendedModelMap model = new ExtendedModelMap();
    assertThat(orderController.newOrder(new org.mybatis.jpetstore.domain.Order(), false, true, session, model))
        .isEqualTo("common/Error");
    assertThat(model).containsEntry("message", reason);
    verify(session, never()).removeAttribute(QuizController.QUIZ_SESSION);
    verify(session, never()).removeAttribute("order");
    assertThat(orderController.newOrder(new org.mybatis.jpetstore.domain.Order(), false, true, session,
        new ExtendedModelMap())).isEqualTo("order/ViewOrder");
    verify(orderService, times(2)).placeOrder(any(), anyList());
    verify(session).removeAttribute(QuizController.QUIZ_SESSION);
  }

  @Test
  void invalidQuizConflictDiscardsOnlyQuizResults() {
    HttpSession session = mock(HttpSession.class);
    org.mybatis.jpetstore.domain.Order pending = new org.mybatis.jpetstore.domain.Order();
    prepareConfirmation(session, pending);
    when(session.getAttribute("order")).thenReturn(pending);
    org.mockito.Mockito.doThrow(new InvalidCheckoutQuizException("구매 전 퀴즈를 다시 풀어 주세요.")).when(orderService)
        .placeOrder(any(), anyList());
    assertThat(orderController.newOrder(new org.mybatis.jpetstore.domain.Order(), false, true, session,
        new ExtendedModelMap())).isEqualTo("common/Error");
    verify(session).removeAttribute(QuizController.QUIZ_SESSION);
    verify(session, never()).removeAttribute("order");
    verify(session, never()).setAttribute(org.mockito.ArgumentMatchers.eq("cart"), any());
  }
}
