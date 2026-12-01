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

import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.mybatis.jpetstore.domain.Account;
import org.mybatis.jpetstore.domain.Order;
import org.mybatis.jpetstore.domain.PurchasedAnimal;
import org.mybatis.jpetstore.service.OrderService;
import org.mybatis.jpetstore.service.QuizService;
import org.springframework.stereotype.Service;

/**
 * 로그인한 사용자의 "내 구매 내역 / 내 정보" 질문에 답한다.
 * <p>
 * 대상은 언제나 세션에 로그인된 본인 계정뿐이다 (요청 값으로 다른 사용자를 지정할 수 없다).
 * <ul>
 * <li>구매 내역: 주문번호, 주문일, 총액, 상태, 산 동물과 수량, 퀴즈 결과. Claude 가 이 정보만 근거로 답한다. 주소/카드 정보는 넘기지 않는다</li>
 * <li>내 정보(이름, 이메일, 연락처, 주소 등): 개인정보라 외부 AI 로 보내지 않고 정해진 문구로 보여준다</li>
 * </ul>
 */
@Service
public class MyAccountAnswerService {

  /** 답변에 쓰는 최근 주문 수. */
  static final int MAX_ORDERS = 10;

  static final String LOGIN_REQUIRED = "구매 내역이나 내 정보는 로그인한 뒤에 물어볼 수 있어요.\n로그인하고 다시 질문해 주세요.";

  private static final List<String> INFO_WORDS = List.of("내정보", "나의정보", "제정보", "내계정", "제계정", "계정정보", "회원정보", "내주소",
      "제주소", "내이메일", "제이메일", "내연락처", "제연락처", "내전화", "제전화", "내프로필", "제프로필", "내이름", "제이름");

  private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

  private final OrderService orderService;
  private final QuizService quizService;
  private final ClaudeAnswerWriter answerWriter;

  public MyAccountAnswerService(OrderService orderService, QuizService quizService, ClaudeAnswerWriter answerWriter) {
    this.orderService = orderService;
    this.quizService = quizService;
    this.answerWriter = answerWriter;
  }

  /**
   * @param account
   *          로그인한 사용자 (로그인하지 않았으면 null)
   */
  public ChatReply answer(String question, Account account) {
    if (account == null) {
      return new ChatReply("ok", LOGIN_REQUIRED, null, null, List.of(new ChatLink("로그인하러 가기 →", "/account")));
    }
    if (asksAccountInfo(question)) {
      return accountInfo(account);
    }
    return orderHistory(question, account);
  }

  static boolean asksAccountInfo(String question) {
    String normalized = question == null ? "" : question.toLowerCase(Locale.ROOT).replaceAll("\\s+", "");
    for (String word : INFO_WORDS) {
      if (normalized.contains(word)) {
        return true;
      }
    }
    return false;
  }

  /** 개인정보는 Claude 에 보내지 않고 그대로 보여준다. 비밀번호는 다루지 않는다. */
  private static ChatReply accountInfo(Account account) {
    StringBuilder reply = new StringBuilder("회원님의 계정 정보예요.");
    line(reply, "아이디", account.getUsername());
    line(reply, "이름", join(" ", account.getFirstName(), account.getLastName()));
    line(reply, "이메일", account.getEmail());
    line(reply, "연락처", account.getPhone());
    line(reply, "주소", join(", ", account.getAddress1(), account.getAddress2(), account.getCity(), account.getState(),
        account.getZip(), account.getCountry()));
    line(reply, "관심 카테고리", account.getFavouriteCategoryId());
    reply.append("\n정보를 바꾸려면 계정 수정 페이지를 이용해 주세요.");
    return new ChatReply("ok", reply.toString(), null, null, List.of(new ChatLink("계정 정보 수정 →", "/account/edit")));
  }

  private ChatReply orderHistory(String question, Account account) {
    List<Order> orders = new ArrayList<>(orderService.getOrdersByUsername(account.getUsername()));
    List<ChatLink> links = new ArrayList<>();
    if (orders.isEmpty()) {
      return new ChatReply("ok", "아직 주문하신 내역이 없어요. 마음에 드는 반려동물을 찾으면 장바구니에 담아 주문해 보세요.", null);
    }
    orders.sort(Comparator.comparingInt(Order::getOrderId).reversed());
    if (orders.size() > MAX_ORDERS) {
      orders = orders.subList(0, MAX_ORDERS);
    }
    Map<Integer, List<PurchasedAnimal>> animals = new LinkedHashMap<>();
    for (PurchasedAnimal animal : quizService.getPurchasedAnimalList(account.getUsername())) {
      animals.computeIfAbsent(animal.getOrderId(), id -> new ArrayList<>()).add(animal);
    }

    StringBuilder summary = new StringBuilder("회원님의 최근 주문 내역이에요. (최근 " + orders.size() + "건)");
    for (Order order : orders) {
      summary.append("\n• 주문번호 ").append(order.getOrderId());
      if (order.getOrderDate() != null) {
        summary.append(" / ").append(order.getOrderDate().format(DATE));
      }
      summary.append(" / 총 ").append(price(order.getTotalPrice())).append(" / 상태: ").append(status(order.getStatus()));
      for (PurchasedAnimal animal : animals.getOrDefault(order.getOrderId(), List.of())) {
        summary.append("\n   - ").append(animal.getProductName()).append(' ').append(animal.getQuantity()).append("마리");
        summary.append(animal.isQuizTaken()
            ? " (퀴즈 " + animal.getQuizCount() + "문제 중 " + animal.getFirstTryCount() + "문제 한 번에 정답)" : " (퀴즈 기록 없음)");
      }
    }
    links.add(new ChatLink("내 주문 목록 보기 →", "/order/list"));
    links.add(new ChatLink("가장 최근 주문 보기 →", "/order/view?orderId=" + orders.get(0).getOrderId()));

    // 주소, 카드 정보는 넣지 않은 주문 요약만 Claude 에 넘긴다
    String reference = "아래는 질문한 로그인 사용자 본인의 주문 내역이다.\n" + summary;
    String reply = answerWriter == null ? summary.toString() : answerWriter.write(question, reference)
        .filter(text -> !ClaudeAnswerWriter.isOffTopic(text)).orElse(summary.toString());
    return new ChatReply("ok", reply, null, null, links);
  }

  private static void line(StringBuilder reply, String label, String value) {
    if (value != null && !value.isBlank()) {
      reply.append("\n• ").append(label).append(": ").append(value.strip());
    }
  }

  private static String join(String separator, String... parts) {
    List<String> values = new ArrayList<>();
    for (String part : parts) {
      if (part != null && !part.isBlank()) {
        values.add(part.strip());
      }
    }
    return String.join(separator, values);
  }

  private static String price(BigDecimal value) {
    return value == null ? "-" : "$" + value.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString();
  }

  private static String status(String code) {
    if (code == null || code.isBlank()) {
      return "확인 중";
    }
    return "P".equals(code) ? "주문 접수" : code;
  }

}
