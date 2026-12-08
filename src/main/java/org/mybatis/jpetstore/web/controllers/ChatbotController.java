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

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;

import org.mybatis.jpetstore.domain.Account;
import org.mybatis.jpetstore.domain.Cart;
import org.mybatis.jpetstore.domain.CartItem;
import org.mybatis.jpetstore.domain.Item;
import org.mybatis.jpetstore.service.CatalogService;
import org.mybatis.jpetstore.service.chatbot.AdoptionQuizService;
import org.mybatis.jpetstore.service.chatbot.CartAnswerService;
import org.mybatis.jpetstore.service.chatbot.ChatInputGuard;
import org.mybatis.jpetstore.service.chatbot.ChatIntentClassifier;
import org.mybatis.jpetstore.service.chatbot.ChatReply;
import org.mybatis.jpetstore.service.chatbot.ChatbotMessages;
import org.mybatis.jpetstore.service.chatbot.ChatbotRateLimitedException;
import org.mybatis.jpetstore.service.chatbot.ChatbotService;
import org.mybatis.jpetstore.service.chatbot.ChatbotUnavailableException;
import org.mybatis.jpetstore.service.chatbot.MyAccountAnswerService;
import org.mybatis.jpetstore.service.chatbot.PetCareService;
import org.mybatis.jpetstore.service.chatbot.ReviewQuestionService;
import org.mybatis.jpetstore.service.chatbot.SupportAnswers;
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
 * <li>GET /chatbot/quiz, POST /chatbot/quiz : 퀴즈 안내 (장바구니 결제 시 동물별 3~4문제, /quiz 링크)</li>
 * <li>POST /chatbot/review {"productId","message"} : 구매자 후기 질문 (최대 3개 후기 상자 + [후기 더 보기])</li>
 * <li>"내 주문 내역", "내 정보" 질문은 세션에 로그인된 본인의 정보로만 답한다 ({@link MyAccountAnswerService})</li>
 * <li>POST /chatbot/cart {"itemId"} : 챗봇의 [장바구니 담기] 버튼. 세션 장바구니(CartController 와 같은 "cart")에 실제로 담는다</li>
 * </ul>
 * 질문은 먼저 {@link ChatInputGuard} 로 검사한다 (프롬프트 인젝션, 민감 정보 요구, 코드 주입, 너무 긴 질문, 너무 잦은 요청).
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
  private final PetCareService petCareService;
  private final ChatInputGuard inputGuard;
  private final MyAccountAnswerService myAccountAnswerService;
  private final CartAnswerService cartAnswerService;

  public ChatbotController(ChatbotService chatbotService, AdoptionQuizService adoptionQuizService,
      ReviewQuestionService reviewQuestionService, ChatIntentClassifier intentClassifier, CatalogService catalogService,
      PetCareService petCareService, ChatInputGuard inputGuard, MyAccountAnswerService myAccountAnswerService,
      CartAnswerService cartAnswerService) {
    this.chatbotService = chatbotService;
    this.adoptionQuizService = adoptionQuizService;
    this.reviewQuestionService = reviewQuestionService;
    this.intentClassifier = intentClassifier;
    this.catalogService = catalogService;
    this.petCareService = petCareService;
    this.inputGuard = inputGuard;
    this.myAccountAnswerService = myAccountAnswerService;
    this.cartAnswerService = cartAnswerService;
  }

  /** productId: 사용자가 보고 있는 상품 페이지 (없으면 null). 후기 질문의 대상이 된다. */
  @PostMapping("/chat")
  public ResponseEntity<ChatReply> chat(@RequestBody Map<String, String> request, HttpSession session,
      HttpServletRequest httpRequest) {
    String message = request.get("message");
    ResponseEntity<ChatReply> rejected = screen(message, session, httpRequest);
    if (rejected != null) {
      return rejected;
    }
    String productId = request.get("productId");
    switch (intentClassifier.classify(message)) {
      case EMERGENCY:
        // 진단/증상/응급/죽음: 동물 정보나 상품 추천 없이 동물병원·수의사 상담만 안내한다
        return ResponseEntity.ok(SupportAnswers.emergency(message));
      case REHOME:
        return ResponseEntity.ok(SupportAnswers.rehome());
      case REFUND:
        return ResponseEntity.ok(SupportAnswers.refund(signedInAccount(session)));
      case GREETING:
        return ResponseEntity.ok(SupportAnswers.greeting());
      case THANKS:
        return ResponseEntity.ok(SupportAnswers.thanks());
      case HELP:
        return ResponseEntity.ok(SupportAnswers.help());
      case FOLLOW_UP:
        return ResponseEntity.ok(SupportAnswers.followUp());
      case HOW_TO_BUY:
        return ResponseEntity.ok(SupportAnswers.howToBuy(signedInAccount(session)));
      case NAMING:
        return ResponseEntity.ok(SupportAnswers.naming());
      case SIGN_UP:
        return ResponseEntity.ok(SupportAnswers.signUp(signedInAccount(session)));
      case STORE_UNKNOWN:
        return ResponseEntity.ok(SupportAnswers.storeUnknown());
      case FOOD_SAFETY:
        return ResponseEntity.ok(petCareService.answerFoodSafety(message, productId));
      case QUIZ:
        return ResponseEntity.ok(adoptionQuizService.start(signedInAccount(session)));
      case REVIEW:
        return ResponseEntity.ok(reviewQuestionService.ask(productId, message, signedInAccount(session)));
      case PRICE_STOCK:
        return ResponseEntity.ok(chatbotService.answerPriceAndStock(message, productId));
      case CART:
        return ResponseEntity
            .ok(cartAnswerService.answer((Cart) session.getAttribute("cart"), signedInAccount(session)));
      case MY_ACCOUNT:
        // 대상은 세션에 로그인된 본인뿐이다 (요청 값으로 다른 사용자를 지정할 수 없다)
        return ResponseEntity.ok(myAccountAnswerService.answer(message, signedInAccount(session)));
      case CARE:
        ChatReply care = petCareService.answer(message, productId);
        return ResponseEntity.ok(care != null ? care : chatbotService.answer(message, productId));
      default:
        return ResponseEntity.ok(chatbotService.answer(message, productId));
    }
  }

  /** 로그인한 사용자 (로그인하지 않았으면 null). */
  static Account signedInAccount(HttpSession session) {
    Object bean = session.getAttribute("accountBean");
    if (bean instanceof AccountController.AccountSession) {
      AccountController.AccountSession accountSession = (AccountController.AccountSession) bean;
      return accountSession.isAuthenticated() ? accountSession.getAccount() : null;
    }
    return null;
  }

  /** 막아야 하는 질문이면 거절 응답, 아니면 null. 막힌 질문은 로그에 앞부분만 남긴다. */
  private ResponseEntity<ChatReply> screen(String message, HttpSession session, HttpServletRequest httpRequest) {
    if (!inputGuard.allowRequest(session, httpRequest.getRemoteAddr())) {
      return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(ChatReply.blocked(ChatInputGuard.TOO_MANY_REPLY));
    }
    // 챗봇 화면은 빈 질문을 보내지 않는다. 직접 만든 요청이 의도 분류에서 NPE(500)를 내지 않게 400 으로 돌려준다
    if (message == null || message.isBlank()) {
      return ResponseEntity.badRequest().body(ChatReply.blocked("질문을 입력해 주세요."));
    }
    String reason = inputGuard.check(message);
    if (reason == null) {
      return null;
    }
    // 줄바꿈을 지워 로그 위조(가짜 로그 줄 끼워 넣기)를 막는다
    String excerpt = (message.length() > 80 ? message.substring(0, 80) + "..." : message).replaceAll("[\\r\\n\\t]",
        " ");
    log.warn("Chatbot input blocked: {}", excerpt);
    return ResponseEntity.badRequest().body(ChatReply.blocked(reason));
  }

  @GetMapping("/quiz")
  public ChatReply startQuiz(HttpSession session) {
    return adoptionQuizService.start(signedInAccount(session));
  }

  @PostMapping("/quiz")
  public ChatReply submitQuiz(@RequestBody Map<String, Object> answers, HttpSession session) {
    return adoptionQuizService.submit(answers, signedInAccount(session));
  }

  @PostMapping("/review")
  public ResponseEntity<ChatReply> askReview(@RequestBody Map<String, String> request, HttpSession session,
      HttpServletRequest httpRequest) {
    ResponseEntity<ChatReply> rejected = screen(request.get("message"), session, httpRequest);
    if (rejected != null) {
      return rejected;
    }
    return ResponseEntity
        .ok(reviewQuestionService.ask(request.get("productId"), request.get("message"), signedInAccount(session)));
  }

  /**
   * 챗봇의 [장바구니 담기] 버튼. CartController#addItemToCart 와 같은 방식으로 세션 장바구니에 담는다. 이미 담긴 품목이면 수량을 1 늘린다. 남은 수량보다 많이 담지는 않는다.
   */
  @PostMapping("/cart")
  public ResponseEntity<Map<String, Object>> addToCart(@RequestBody Map<String, String> request, HttpSession session) {
    String itemId = request.get("itemId");
    Item item = itemId == null || itemId.isBlank() ? null : catalogService.getItem(itemId.trim());
    if (item == null || item.getProduct() == null || !item.getProduct().isActive()) {
      return cartResponse(HttpStatus.BAD_REQUEST, ChatbotMessages.CART_ITEM_NOT_FOUND, null);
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
      return cartResponse(HttpStatus.CONFLICT, ChatbotMessages.cartSoldOut(label), cart);
    }
    if (inCart >= stock) {
      return cartResponse(HttpStatus.CONFLICT, ChatbotMessages.cartStockLimit(label, stock), cart);
    }
    if (inCart > 0) {
      cart.incrementQuantityByItemId(item.getItemId());
    } else {
      cart.addItem(item, true);
    }
    return cartResponse(HttpStatus.OK, ChatbotMessages.cartAdded(label, inCart + 1, totalQuantity(cart)), cart);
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

  /** AI API 분당 호출 한도. {@link #handleUnavailable} 보다 구체적인 예외라 이쪽이 먼저 잡는다. */
  @ExceptionHandler(ChatbotRateLimitedException.class)
  @ResponseStatus(HttpStatus.TOO_MANY_REQUESTS)
  public Map<String, String> handleRateLimited(ChatbotRateLimitedException e) {
    log.warn("Chatbot rate limited: {}", e.getMessage());
    return Collections.singletonMap("reply", ChatInputGuard.TOO_MANY_REPLY);
  }

  /** AI 연결 실패. 원인(API 키 누락, HTTP 코드 등)은 로그에만 남기고 사용자에게는 정해진 문구만 보여준다. */
  @ExceptionHandler(ChatbotUnavailableException.class)
  @ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
  public Map<String, String> handleUnavailable(ChatbotUnavailableException e) {
    log.warn("Chatbot unavailable: {}", e.getMessage());
    return Collections.singletonMap("reply", ChatbotMessages.AI_UNAVAILABLE);
  }

  /** 그 밖의 예상하지 못한 오류도 내부 내용(예외 메시지, 스택)을 보여주지 않는다. */
  @ExceptionHandler(Exception.class)
  @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
  public Map<String, String> handleUnexpected(Exception e) {
    log.error("Chatbot error", e);
    return Collections.singletonMap("reply", ChatbotMessages.UNEXPECTED_ERROR);
  }

}
