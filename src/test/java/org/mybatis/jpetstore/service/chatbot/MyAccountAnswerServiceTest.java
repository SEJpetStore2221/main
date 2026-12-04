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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mybatis.jpetstore.domain.Account;
import org.mybatis.jpetstore.domain.Order;
import org.mybatis.jpetstore.domain.PurchasedAnimal;
import org.mybatis.jpetstore.service.OrderService;
import org.mybatis.jpetstore.service.QuizService;

@ExtendWith(MockitoExtension.class)
class MyAccountAnswerServiceTest {

  @Mock
  private OrderService orderService;

  @Mock
  private QuizService quizService;

  @Mock
  private ClaudeAnswerWriter answerWriter;

  @InjectMocks
  private MyAccountAnswerService service;

  @Test
  void requiresLogin() {
    ChatReply reply = service.answer("내 주문 내역", null);
    assertThat(reply.getReply()).isEqualTo(ChatbotMessages.LOGIN_REQUIRED);
    assertThat(reply.getLinks()).extracting("url").containsExactly("/account");
    verifyNoInteractions(orderService, quizService, answerWriter);
  }

  @Test
  void ordersOfSignedInUserOnlyWithoutAddressOrCard() {
    when(orderService.getOrdersByUsername("j2ee")).thenReturn(List.of(order(1001), order(1002)));
    when(quizService.getPurchasedAnimalList("j2ee")).thenReturn(List.of(animal(1002, "Poodle", 1, 3, 2)));
    when(answerWriter.write(eq(ClaudeAnswerWriter.Task.ORDER_HISTORY), eq("내 주문 내역 알려줘"), anyString()))
        .thenReturn(Optional.of("최근에 푸들 1마리를 주문하셨어요."));

    ChatReply reply = service.answer("내 주문 내역 알려줘", account());

    assertThat(reply.getReply()).isEqualTo("최근에 푸들 1마리를 주문하셨어요.");
    assertThat(reply.getLinks()).extracting("url").containsExactly("/order/list", "/order/view?orderId=1002");
    // Claude 에는 주문 요약만: 최신순, 동물/퀴즈 포함, 주소·카드 정보 없음
    verify(answerWriter).write(eq(ClaudeAnswerWriter.Task.ORDER_HISTORY), eq("내 주문 내역 알려줘"),
        argThat(reference -> reference.indexOf("주문번호 1002") < reference.indexOf("주문번호 1001")
            && reference.contains("Poodle 1마리") && reference.contains("퀴즈 3문제 중 2문제") && !reference.contains("Seoul")
            && !reference.contains("9999")));
  }

  @Test
  void templateWhenClaudeUnavailable() {
    when(orderService.getOrdersByUsername("j2ee")).thenReturn(List.of(order(1001)));
    when(answerWriter.write(any(), anyString(), anyString())).thenReturn(Optional.empty());
    assertThat(service.answer("제가 산 거 뭐예요?", account()).getReply()).contains("주문번호 1001", "$18.50", "주문 접수");
  }

  @Test
  void accountInfoIsNotSentToClaude() {
    ChatReply reply = service.answer("내 정보 알려줘", account());
    assertThat(reply.getReply()).contains("j2ee", "ABC XYX", "yourname@yourdomain.com", "Seoul");
    assertThat(reply.getLinks()).extracting("url").containsExactly("/account/edit");
    verify(answerWriter, never()).write(any(), anyString(), anyString());
  }

  @Test
  void noOrders() {
    when(orderService.getOrdersByUsername("j2ee")).thenReturn(List.of());
    assertThat(service.answer("내 주문 내역", account()).getReply()).contains("아직 주문하신 내역이 없어요");
  }

  private static Account account() {
    Account account = new Account();
    account.setUsername("j2ee");
    account.setFirstName("ABC");
    account.setLastName("XYX");
    account.setEmail("yourname@yourdomain.com");
    account.setCity("Seoul");
    return account;
  }

  private static Order order(int id) {
    Order order = new Order();
    order.setOrderId(id);
    order.setOrderDate(LocalDateTime.of(2026, 12, 1, 10, 0));
    order.setTotalPrice(new BigDecimal("18.5"));
    order.setStatus("P");
    order.setShipCity("Seoul");
    order.setCreditCard("9999 9999 9999 9999");
    return order;
  }

  private static PurchasedAnimal animal(int orderId, String name, int quantity, int quizCount, int firstTry) {
    PurchasedAnimal animal = new PurchasedAnimal();
    animal.setOrderId(orderId);
    animal.setProductName(name);
    animal.setQuantity(quantity);
    animal.setQuizCount(quizCount);
    animal.setFirstTryCount(firstTry);
    return animal;
  }

}
