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

import java.util.Collections;
import java.util.List;

import org.mybatis.jpetstore.domain.ProductMatch;

/**
 * 챗봇 응답 (JSON 으로 직렬화). 상담/퀴즈/후기 질문 세 기능이 같은 형식을 쓴다.
 */
public class ChatReply {

  static final String OK = "ok";
  static final String BLOCKED = "blocked";

  /** ok: 정상 응답, blocked: 입력 검사에서 막힘. */
  private final String status;
  private final String reply;
  private final List<ProductMatch> products;
  /** 가격/남은 수량 질문일 때만 채운다. 챗봇 화면이 품목마다 [장바구니 담기] 버튼을 그린다. */
  private final List<ItemOffer> items;
  /** 답변 아래 링크 (퀴즈 페이지, 정보 출처 등). */
  private final List<ChatLink> links;
  /** 답변 아래 버튼. 누르면 message 를 사용자의 다음 질문으로 보낸다 (예: "푸들 키우는 법과 특징 알려줘"). */
  private List<ChatAction> actions = Collections.emptyList();
  /** 후기 질문일 때 상자로 보여줄 후기 (최대 3개, 작성자 정보 없음). */
  private List<ReviewCard> reviews = Collections.emptyList();

  public ChatReply(String status, String reply, List<ProductMatch> products) {
    this(status, reply, products, null);
  }

  public ChatReply(String status, String reply, List<ProductMatch> products, List<ItemOffer> items) {
    this(status, reply, products, items, null);
  }

  public ChatReply(String status, String reply, List<ProductMatch> products, List<ItemOffer> items,
      List<ChatLink> links) {
    this.status = status;
    this.reply = reply;
    this.products = products == null ? Collections.emptyList() : products;
    this.items = items == null ? Collections.emptyList() : items;
    this.links = links == null ? Collections.emptyList() : links;
  }

  /** 정상 응답 (상품·품목·링크 없음). */
  public static ChatReply ok(String reply) {
    return new ChatReply(OK, reply, null);
  }

  /** 상품 카드가 붙은 정상 응답. */
  public static ChatReply ok(String reply, List<ProductMatch> products) {
    return new ChatReply(OK, reply, products);
  }

  /** [장바구니 담기] 버튼을 그릴 품목이 붙은 정상 응답 (가격/남은 수량 질문). */
  public static ChatReply okWithItems(String reply, List<ItemOffer> items) {
    return new ChatReply(OK, reply, null, items);
  }

  /** 답변 아래 링크가 붙은 정상 응답. */
  public static ChatReply okWithLinks(String reply, List<ChatLink> links) {
    return new ChatReply(OK, reply, null, null, links);
  }

  /** 입력 검사에서 막힌 질문 (악의적인 프롬프트, 너무 긴 질문, 너무 잦은 요청). */
  public static ChatReply blocked(String reply) {
    return new ChatReply(BLOCKED, reply, null);
  }

  public String getStatus() {
    return status;
  }

  public String getReply() {
    return reply;
  }

  public List<ProductMatch> getProducts() {
    return products;
  }

  public List<ItemOffer> getItems() {
    return items;
  }

  public List<ChatLink> getLinks() {
    return links;
  }

  public List<ChatAction> getActions() {
    return actions;
  }

  public List<ReviewCard> getReviews() {
    return reviews;
  }

  /** 후기 상자를 붙인다 (this 를 돌려줌). */
  public ChatReply withReviews(List<ReviewCard> reviews) {
    this.reviews = reviews == null ? Collections.emptyList() : reviews;
    return this;
  }

  /** 버튼을 붙인다 (this 를 돌려줌). */
  public ChatReply withActions(List<ChatAction> actions) {
    this.actions = actions == null ? Collections.emptyList() : actions;
    return this;
  }

}
