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
import java.util.List;
import java.util.Locale;

import org.mybatis.jpetstore.domain.Account;

/**
 * 챗봇이 직접 판단하면 안 되는 질문의 정해진 답.
 * <ul>
 * <li>병 진단 / 증상 / 응급 / 죽음 → 동물 특징이나 상품 추천 없이 가까운 동물병원과 수의사 상담만 안내한다</li>
 * <li>환불 / 교환 / 반품 → 상담사 전화 연결을 안내한다</li>
 * <li>버리기 / 파양 → 새 가족 찾기, 동물보호센터 안내</li>
 * <li>인사, 감사, 기능 질문, 이전 대화 질문, 결제·회원가입 방법, 배송·할인처럼 챗봇이 모르는 가게 이용 질문</li>
 * <li>Claude 가 위험한 질문이라고 표시한 답 ({@link ClaudeAnswerWriter#SAFETY}) → 상품 링크와 버튼을 빼고 답만</li>
 * </ul>
 * 모두 Claude 를 부르지 않는 정해진 문구다 (마지막 것만 Claude 가 쓴 문장).
 */
public final class SupportAnswers {

  /** 죽음을 가리키는 말 → 위로와 함께 안내한다. */
  private static final List<String> DEATH_WORDS = List.of("죽었", "죽어", "죽을", "죽음", "죽은", "사망", "무지개다리", "숨을안쉬", "숨을안쉬어",
      "숨이멎", "떠났어", "떠나보냈");

  private SupportAnswers() {
  }

  /** 응급 / 증상 / 진단 / 죽음 질문의 답. 상품 링크나 추가 추천은 붙이지 않는다. */
  public static ChatReply emergency(String question) {
    String normalized = question == null ? "" : question.toLowerCase(Locale.ROOT).replaceAll("\\s+", "");
    boolean death = false;
    for (String word : DEATH_WORDS) {
      death |= normalized.contains(word);
    }
    // 다른 응급 증상 없이 밥만 잘 안 먹으면 놀라게 하지 않고 지켜볼 점과 병원에 갈 때를 알려준다
    boolean appetiteOnly = !death && !ChatIntentClassifier.hasUrgentSymptom(normalized);
    String reply = death ? ChatbotMessages.DEATH : appetiteOnly ? ChatbotMessages.APPETITE : ChatbotMessages.EMERGENCY;
    return new ChatReply("ok", reply, null, null,
        List.of(new ChatLink(ChatbotMessages.LINK_FIND_HOSPITAL, ChatbotMessages.FIND_HOSPITAL_URL)));
  }

  /**
   * 환불 / 교환 / 반품 질문의 답. 번호는 예시용 가상 번호라 글로만 안내하고 전화 걸기(tel:) 버튼은 두지 않는다. 로그인했으면 주문 목록 링크를 붙인다 (주문 번호 확인용).
   */
  public static ChatReply refund(Account account) {
    List<ChatLink> links = new ArrayList<>();
    if (account != null) {
      links.add(new ChatLink(ChatbotMessages.LINK_ORDER_LIST, "/order/list"));
    }
    return new ChatReply("ok", ChatbotMessages.REFUND, null, null, links);
  }

  /** 버리기 / 파양: 몰래 버리면 안 되는 이유와 새 가족 찾기, 동물보호센터 안내. */
  public static ChatReply rehome() {
    return new ChatReply("ok", ChatbotMessages.REHOME, null, null,
        List.of(new ChatLink(ChatbotMessages.LINK_ANIMAL_SHELTER, ChatbotMessages.ANIMAL_SHELTER_URL)));
  }

  public static ChatReply greeting() {
    return ChatbotService.withExampleQuestions(ChatbotMessages.GREETING);
  }

  public static ChatReply thanks() {
    return new ChatReply("ok", ChatbotMessages.THANKS, null);
  }

  /** 챗봇이 할 수 있는 일 + 예시 질문 버튼. */
  public static ChatReply help() {
    List<ChatAction> actions = new ArrayList<>();
    for (String question : ChatbotMessages.HELP_QUESTIONS) {
      actions.add(new ChatAction(question, question));
    }
    return new ChatReply("ok", ChatbotMessages.HELP, null).withActions(actions);
  }

  /** 대화를 저장하지 않아 "아까 말한 거"를 알 수 없다. */
  public static ChatReply followUp() {
    return new ChatReply("ok", ChatbotMessages.FOLLOW_UP, null);
  }

  /** 결제 순서 (로그인 → 장바구니 → 결제할 때 퀴즈). 로그인 전이면 로그인 링크부터. */
  public static ChatReply howToBuy(Account account) {
    List<ChatLink> links = new ArrayList<>();
    if (account == null) {
      links.add(new ChatLink(ChatbotMessages.LINK_LOGIN, "/account"));
    }
    links.add(new ChatLink(ChatbotMessages.LINK_CART, "/cart"));
    return new ChatReply("ok", ChatbotMessages.HOW_TO_BUY, null, null, links);
  }

  /** 이름 추천: 준비된 정보가 없으므로 한 문장으로만 (상품 소개 없음). */
  public static ChatReply naming() {
    return new ChatReply("ok", ChatbotMessages.NAMING, null);
  }

  public static ChatReply signUp(Account account) {
    if (account != null) {
      return new ChatReply("ok", ChatbotMessages.SIGN_UP_ALREADY, null, null,
          List.of(new ChatLink(ChatbotMessages.LINK_ACCOUNT_EDIT, "/account/edit")));
    }
    return new ChatReply("ok", ChatbotMessages.SIGN_UP, null, null,
        List.of(new ChatLink(ChatbotMessages.LINK_SIGN_UP, "/account/new")));
  }

  /** 배송 일정, 할인, 쿠폰: 실제 정보가 없으므로 지어내지 않고 문의처만. */
  public static ChatReply storeUnknown() {
    return new ChatReply("ok", ChatbotMessages.STORE_UNKNOWN, null);
  }

  /** Claude 가 위험한 질문(동물 해치기, 불법)이라고 표시한 답. 표시를 떼고, 상품 링크·버튼·출처 없이 답만 보여준다. */
  public static ChatReply safety(String claudeAnswer) {
    return new ChatReply("ok", ClaudeAnswerWriter.withoutSafetyMark(claudeAnswer), null);
  }

}
