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

import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

import javax.servlet.http.HttpSession;

import org.mybatis.jpetstore.domain.Cart;
import org.mybatis.jpetstore.domain.CartItem;
import org.mybatis.jpetstore.domain.Item;
import org.mybatis.jpetstore.service.CatalogService;
import org.mybatis.jpetstore.service.chatbot.AdoptionQuizService;
import org.mybatis.jpetstore.service.chatbot.ChatIntentClassifier;
import org.mybatis.jpetstore.service.chatbot.ChatReply;
import org.mybatis.jpetstore.service.chatbot.ChatbotService;
import org.mybatis.jpetstore.service.chatbot.ChatbotUnavailableException;
import org.mybatis.jpetstore.service.chatbot.ReviewQuestionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * AI 챗봇 JSON API. 화면은 webapp/js/chatbot.js (모든 페이지 우하단 위젯).
 * <ul>
 * <li>POST /chatbot/chat {"message","productId"} : 챗봇 화면이 쓰는 단일 창구. 질문 내용으로 기능을 골라 보낸다
 * ({@link ChatIntentClassifier})</li>
 * <li>GET /chatbot/quiz, POST /chatbot/quiz {answers} : 입양 전 퀴즈 (준비 중)</li>
 * <li>POST /chatbot/review {"productId","message"} : 구매자 후기 질문 (준비 중)</li>
 * <li>POST /chatbot/cart {"itemId"} : 챗봇의 [장바구니 담기] 버튼. 세션 장바구니(CartController 와 같은 "cart")에 실제로 담는다</li>
 * </ul>
 */
@RestController
@RequestMapping("/chatbot")
public class ChatbotController {

  private static final Logger log = LoggerFactory.getLogger(ChatbotController.class);

  private final ChatbotService chatbotService;
  private final AdoptionQuizService adoptionQuizService;
  private final ReviewQuestionService reviewQuestionService;
  private final ChatIntentClassifier intentClassifier;
  private final CatalogService catalogService;

  public ChatbotController(ChatbotService chatbotService, AdoptionQuizService adoptionQuizService,
      ReviewQuestionService reviewQuestionService, ChatIntentClassifier intentClassifier,
      CatalogService catalogService) {
    this.chatbotService = chatbotService;
    this.adoptionQuizService = adoptionQuizService;
    this.reviewQuestionService = reviewQuestionService;
    this.intentClassifier = intentClassifier;
    this.catalogService = catalogService;
  }

  /** productId: 사용자가 보고 있는 상품 페이지 (없으면 null). 후기 질문의 대상이 된다. */
  @PostMapping("/chat")
  public ChatReply chat(@RequestBody Map<String, String> request) {
    String message = request.get("message");
    switch (intentClassifier.classify(message)) {
      case QUIZ:
        return adoptionQuizService.start();
      case REVIEW:
        return reviewQuestionService.ask(request.get("productId"), message);
      case PRICE_STOCK:
        return chatbotService.answerPriceAndStock(message, request.get("productId"));
      default:
        return chatbotService.answer(message);
    }
  }

  @GetMapping("/quiz")
  public ChatReply startQuiz() {
    return adoptionQuizService.start();
  }

  @PostMapping("/quiz")
  public ChatReply submitQuiz(@RequestBody Map<String, Object> answers) {
    return adoptionQuizService.submit(answers);
  }

  @PostMapping("/review")
  public ChatReply askReview(@RequestBody Map<String, String> request) {
    return reviewQuestionService.ask(request.get("productId"), request.get("message"));
  }

  /**
   * 챗봇의 [장바구니 담기] 버튼. CartController#addItemToCart 와 같은 방식으로 세션 장바구니에 담는다. 이미 담긴 품목이면 수량을 1 늘린다. 남은 수량보다 많이 담지는 않는다.
   */
  @PostMapping("/cart")
  public ResponseEntity<Map<String, Object>> addToCart(@RequestBody Map<String, String> request, HttpSession session) {
    String itemId = request.get("itemId");
    Item item = itemId == null || itemId.isBlank() ? null : catalogService.getItem(itemId.trim());
    if (item == null) {
      return cartResponse(HttpStatus.BAD_REQUEST, "담을 상품을 찾지 못했어요.", null);
    }
    String label = item.getProduct().getName()
        + (item.getAttribute1() == null ? "" : " (" + item.getAttribute1() + ")");
    int stock = item.getQuantity();

    Cart cart = (Cart) session.getAttribute("cart");
    if (cart == null) {
      cart = new Cart();
      session.setAttribute("cart", cart);
    }
    int inCart = cartQuantity(cart, item.getItemId());
    if (stock <= 0) {
      return cartResponse(HttpStatus.CONFLICT, label + "은(는) 지금 품절이라 담을 수 없어요.", cart);
    }
    if (inCart >= stock) {
      return cartResponse(HttpStatus.CONFLICT, label + "은(는) 남은 수량(" + stock + ")만큼 이미 장바구니에 담겨 있어요.", cart);
    }
    if (inCart > 0) {
      cart.incrementQuantityByItemId(item.getItemId());
    } else {
      cart.addItem(item, true);
    }
    return cartResponse(HttpStatus.OK,
        label + "을(를) 장바구니에 담았어요. (이 품목 " + (inCart + 1) + "개, 장바구니 전체 " + totalQuantity(cart) + "개)", cart);
  }

  private static int cartQuantity(Cart cart, String itemId) {
    for (Iterator<CartItem> it = cart.getAllCartItems(); it.hasNext();) {
      CartItem cartItem = it.next();
      if (cartItem.getItem().getItemId().equals(itemId)) {
        return cartItem.getQuantity();
      }
    }
    return 0;
  }

  private static int totalQuantity(Cart cart) {
    int total = 0;
    for (Iterator<CartItem> it = cart.getAllCartItems(); it.hasNext();) {
      total += it.next().getQuantity();
    }
    return total;
  }

  private static ResponseEntity<Map<String, Object>> cartResponse(HttpStatus status, String reply, Cart cart) {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("status", status == HttpStatus.OK ? "added" : "rejected");
    body.put("reply", reply);
    body.put("cartQuantity", cart == null ? 0 : totalQuantity(cart));
    return ResponseEntity.status(status).body(body);
  }

  @ExceptionHandler(ChatbotUnavailableException.class)
  @ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
  public Map<String, String> handleUnavailable(ChatbotUnavailableException e) {
    log.warn("Chatbot unavailable: {}", e.getMessage());
    return Collections.singletonMap("reply", "지금은 AI 챗봇을 사용할 수 없어요. (" + e.getMessage() + ")");
  }

}
