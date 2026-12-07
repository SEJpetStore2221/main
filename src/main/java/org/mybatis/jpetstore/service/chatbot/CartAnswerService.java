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

import org.mybatis.jpetstore.domain.Account;
import org.mybatis.jpetstore.domain.Cart;
import org.mybatis.jpetstore.domain.CartItem;
import org.mybatis.jpetstore.domain.Item;
import org.springframework.stereotype.Service;

/**
 * "장바구니에 뭐 담았어?" 질문. 장바구니는 세션에 있으므로 로그인 전에도 보여주고, 로그인 여부에 따라 다음 단계 안내를 나눈다.
 * <ul>
 * <li>로그인 전: 담은 품목 + "결제하려면 로그인이 필요해요" + 로그인 링크</li>
 * <li>로그인 후: 담은 품목 + 결제하기 링크 + 결제 전 동물별 3~4문제 퀴즈 안내</li>
 * </ul>
 * 숫자(가격, 수량)가 정확해야 해서 Claude 를 거치지 않고 정해진 형식으로 답한다.
 */
@Service
public class CartAnswerService {

  public ChatReply answer(Cart cart, Account account) {
    boolean signedIn = account != null;
    List<ChatLink> links = new ArrayList<>();
    if (cart == null || cart.getNumberOfItems() == 0) {
      String reply = ChatbotMessages.CART_EMPTY + (signedIn ? "" : "\n" + ChatbotMessages.CART_EMPTY_BEFORE_LOGIN);
      String example = ChatbotMessages.EXAMPLE_QUESTIONS.get(0);
      return new ChatReply("ok", reply, null).withActions(List.of(new ChatAction(example, example)));
    }

    StringBuilder reply = new StringBuilder(
        signedIn ? ChatbotMessages.cartSignedIn(account.getFirstName()) : ChatbotMessages.CART_BEFORE_LOGIN);
    int count = 0;
    for (CartItem cartItem : cart.getCartItemList()) {
      Item item = cartItem.getItem();
      String name = item.getProduct() == null ? item.getItemId() : item.getProduct().getName();
      if (item.getAttribute1() != null && !item.getAttribute1().isBlank()) {
        name += " (" + item.getAttribute1().strip() + ")";
      }
      reply.append('\n').append(ChatbotMessages.cartLine(name, cartItem.getQuantity(), cartItem.getTotal()));
      count += cartItem.getQuantity();
    }
    reply.append('\n').append(ChatbotMessages.cartTotal(count, cart.getSubTotal()));
    links.add(new ChatLink(ChatbotMessages.LINK_CART, "/cart"));
    if (signedIn) {
      reply.append('\n').append(ChatbotMessages.CART_CHECKOUT_QUIZ);
      links.add(new ChatLink(ChatbotMessages.LINK_CHECKOUT, "/cart/checkout"));
    } else {
      reply.append('\n').append(ChatbotMessages.CART_LOGIN_TO_CHECKOUT);
      links.add(new ChatLink(ChatbotMessages.LINK_LOGIN, "/account"));
    }
    return new ChatReply("ok", reply.toString(), null, null, links);
  }

}
