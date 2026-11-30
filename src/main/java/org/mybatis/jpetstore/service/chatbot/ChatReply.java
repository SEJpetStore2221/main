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

  /** ok: 정상 응답, coming_soon: 준비 중인 기능. */
  private final String status;
  private final String reply;
  private final List<ProductMatch> products;
  /** 가격/남은 수량 질문일 때만 채운다. 챗봇 화면이 품목마다 [장바구니 담기] 버튼을 그린다. */
  private final List<ItemOffer> items;

  public ChatReply(String status, String reply, List<ProductMatch> products) {
    this(status, reply, products, null);
  }

  public ChatReply(String status, String reply, List<ProductMatch> products, List<ItemOffer> items) {
    this.status = status;
    this.reply = reply;
    this.products = products == null ? Collections.emptyList() : products;
    this.items = items == null ? Collections.emptyList() : items;
  }

  public static ChatReply comingSoon(String reply) {
    return new ChatReply("coming_soon", reply, null);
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

}
