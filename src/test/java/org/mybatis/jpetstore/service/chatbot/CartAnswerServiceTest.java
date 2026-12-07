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

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.mybatis.jpetstore.domain.Account;
import org.mybatis.jpetstore.domain.Cart;
import org.mybatis.jpetstore.domain.Item;
import org.mybatis.jpetstore.domain.Product;

class CartAnswerServiceTest {

  private final CartAnswerService service = new CartAnswerService();

  @Test
  void emptyCart() {
    assertThat(service.answer(null, null).getReply()).contains("장바구니가 비어 있어요", "로그인하면 그대로");
    assertThat(service.answer(new Cart(), account()).getReply()).contains("장바구니가 비어 있어요").doesNotContain("로그인");
  }

  @Test
  void beforeLoginShowsItemsAndAsksToLogIn() {
    ChatReply reply = service.answer(cart(), null);
    assertThat(reply.getReply()).contains("(로그인 전)", "Poodle (Male Puppy) 2마리 · $37.00", "합계 2마리 · $37.00",
        "결제하려면 로그인이 필요해요");
    assertThat(reply.getLinks()).extracting("url").containsExactly("/cart", "/account");
  }

  @Test
  void afterLoginGreetsAndOffersCheckoutWithQuiz() {
    ChatReply reply = service.answer(cart(), account());
    assertThat(reply.getReply()).startsWith("ABC님, 장바구니에 담긴 상품이에요.").contains("3~4문제씩 퀴즈").doesNotContain("로그인이 필요");
    assertThat(reply.getLinks()).extracting("url").containsExactly("/cart", "/cart/checkout");
  }

  private static Cart cart() {
    Product product = new Product();
    product.setName("Poodle");
    Item item = new Item();
    item.setItemId("EST-8");
    item.setAttribute1("Male Puppy");
    item.setListPrice(new BigDecimal("18.50"));
    item.setProduct(product);
    Cart cart = new Cart();
    cart.addItem(item, true);
    cart.incrementQuantityByItemId("EST-8");
    return cart;
  }

  private static Account account() {
    Account account = new Account();
    account.setUsername("j2ee");
    account.setFirstName("ABC");
    return account;
  }

}
