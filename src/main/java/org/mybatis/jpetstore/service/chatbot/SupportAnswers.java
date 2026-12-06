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
 * </ul>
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
    String reply = death ? ChatbotMessages.DEATH : ChatbotMessages.EMERGENCY;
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

}
