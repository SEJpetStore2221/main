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

/**
 * 챗봇 답변 아래에 붙는 링크. url 이 "/" 로 시작하면 이 사이트 안 주소(화면에서 contextPath 를 붙임), 아니면 https 외부 주소(출처 등).
 */
public class ChatLink {

  /** 로그인 화면. */
  static final ChatLink LOGIN = new ChatLink(ChatbotMessages.LINK_LOGIN, "/account");
  /** 내 정보 수정 화면. */
  static final ChatLink ACCOUNT_EDIT = new ChatLink(ChatbotMessages.LINK_ACCOUNT_EDIT, "/account/edit");
  /** 장바구니. */
  static final ChatLink CART = new ChatLink(ChatbotMessages.LINK_CART, "/cart");
  /** 내 주문 목록. */
  static final ChatLink ORDER_LIST = new ChatLink(ChatbotMessages.LINK_ORDER_LIST, "/order/list");
  /** 가까운 동물병원 찾기 (외부 지도 검색). */
  static final ChatLink FIND_HOSPITAL = new ChatLink(ChatbotMessages.LINK_FIND_HOSPITAL,
      ChatbotMessages.FIND_HOSPITAL_URL);

  private final String label;
  private final String url;

  public ChatLink(String label, String url) {
    this.label = label;
    this.url = url;
  }

  public String getLabel() {
    return label;
  }

  public String getUrl() {
    return url;
  }

}
