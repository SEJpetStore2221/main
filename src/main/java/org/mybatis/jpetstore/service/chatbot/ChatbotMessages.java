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
import java.math.RoundingMode;
import java.util.List;

/**
 * 챗봇이 사용자에게 보여주는 정해진 문구를 모두 모아 둔 곳. 문구를 고칠 때는 이 파일만 보면 된다.
 * <p>
 * 여기 없는 것:
 * <ul>
 * <li>동물별 키우는 법/먹이/특징/병 정보 (데이터) → {@link PetCareGuide}</li>
 * <li>Claude 에게 주는 답변 규칙 (프롬프트) → {@link ClaudeAnswerWriter#SYSTEM_PROMPT}</li>
 * <li>서버가 응답하지 못할 때 브라우저가 띄우는 문구 (인사말, 연결 오류) → webapp/js/chatbot.js 맨 위 MESSAGES</li>
 * </ul>
 */
public final class ChatbotMessages {

  private ChatbotMessages() {
  }

  // ---- 공통 ----

  public static final String EMPTY_QUESTION = "궁금한 점을 입력해 주세요. 예) 아이와 키우기 좋은 순한 반려동물 추천해줘";

  /** 동물과 관계없는 질문, 또는 관련 동물을 찾지 못한 질문. */
  public static final String OFF_TOPIC = "저는 반려동물 상담 챗봇이라 동물과 관련된 질문에만 답할 수 있어요.\n"
      + "키우고 싶은 동물이나 궁금한 반려동물에 대해 물어봐 주세요. 예를 들면 이런 질문이 있어요.";

  /** 안내와 함께 보여주는 예시 질문 버튼 (누르면 그대로 질문이 간다). */
  public static final List<String> EXAMPLE_QUESTIONS = List.of("아파트에서 키우기 좋은 반려동물 추천해줘", "새 사고 싶어", "페르시안 잘 걸리는 병 알려줘");

  public static final String AI_UNAVAILABLE = "지금은 AI 챗봇을 사용할 수 없어요.";

  // ---- 상품 추천 ----

  public static final String PRODUCTS_FOUND = "질문과 관련 있는 상품을 찾았어요.";
  public static final String NAMED_PRODUCTS = "말씀하신 동물의 상품이에요.";
  public static final String ASK_INFO = "키우는 법이나 특징도 알려드릴까요? 아래 버튼을 눌러 주세요.";
  public static final String ASK_PRICE = "가격과 남은 수량을 보고 바로 장바구니에 담을 수 있어요. 아래 버튼을 눌러 주세요.";

  /** "새 사고 싶어" → "이 가게의 새 상품이에요." */
  public static String categoryProducts(String categoryName) {
    return "이 가게의 " + categoryName + " 상품이에요.";
  }

  public static String infoButtonLabel(String animal) {
    return animal + " 키우는 법·특징 보기";
  }

  public static String infoButtonQuestion(String animal) {
    return animal + " 키우는 법과 특징 알려줘";
  }

  public static String priceButtonLabel(String animal) {
    return animal + " 가격·재고 보기";
  }

  public static String priceButtonQuestion(String animal) {
    return animal + " 가격 얼마야?";
  }

  // ---- 가격 / 남은 수량 ----

  public static final String ASK_WHICH_PRICE = "어떤 상품의 가격이나 남은 수량이 궁금한지 알려주세요. 예) 푸들 가격 얼마야?";
  public static final String PRICE_INTRO = "관련 상품의 가격과 남은 수량이에요.";
  public static final String PRICE_ASK_ADD = "이 상품을 장바구니에 담을까요? 원하는 품목의 [장바구니 담기] 버튼을 눌러 주세요.";
  public static final String PRICE_SOLD_OUT = "아쉽게도 지금은 모두 품절이에요.";

  // ---- [장바구니 담기] 버튼 ----

  public static final String CART_ITEM_NOT_FOUND = "담을 상품을 찾지 못했어요.";

  public static String cartSoldOut(String item) {
    return item + "은(는) 지금 품절이라 담을 수 없어요.";
  }

  public static String cartStockLimit(String item, int stock) {
    return item + "은(는) 남은 수량(" + stock + ")만큼 이미 장바구니에 담겨 있어요.";
  }

  public static String cartAdded(String item, int itemCount, int cartTotal) {
    return item + "을(를) 장바구니에 담았어요. (이 품목 " + itemCount + "개, 장바구니 전체 " + cartTotal + "개)";
  }

  // ---- 장바구니 내역 질문 ----

  public static final String CART_EMPTY = "장바구니가 비어 있어요. 마음에 드는 반려동물을 찾아 [장바구니 담기]를 눌러 보세요.";
  public static final String CART_EMPTY_BEFORE_LOGIN = "로그인하기 전에 담은 상품도 로그인하면 그대로 남아 있어요.";
  public static final String CART_BEFORE_LOGIN = "지금 장바구니에 담긴 상품이에요. (로그인 전)";
  public static final String CART_CHECKOUT_QUIZ = "결제하기를 누르면 담은 동물마다 3문제씩 퀴즈가 나오고, 통과하면 주문할 수 있어요.";
  public static final String CART_LOGIN_TO_CHECKOUT = "결제하려면 로그인이 필요해요. 로그인해도 장바구니는 그대로 남아 있어요.";

  /** 로그인 후: "ABC님, 장바구니에 담긴 상품이에요." (이름이 없으면 인사 없이) */
  public static String cartSignedIn(String firstName) {
    String name = firstName == null ? "" : firstName.strip();
    return (name.isEmpty() ? "" : name + "님, ") + "장바구니에 담긴 상품이에요.";
  }

  public static String cartLine(String item, int quantity, BigDecimal total) {
    return "• " + item + " " + quantity + "마리 · " + price(total);
  }

  public static String cartTotal(int quantity, BigDecimal total) {
    return "합계 " + quantity + "마리 · " + price(total);
  }

  // ---- 내 구매 내역 / 내 정보 ----

  public static final String LOGIN_REQUIRED = "구매 내역이나 내 정보는 로그인한 뒤에 물어볼 수 있어요.\n로그인하고 다시 질문해 주세요.";
  public static final String ACCOUNT_INFO_INTRO = "회원님의 계정 정보예요.";
  public static final String ACCOUNT_EDIT_NOTE = "정보를 바꾸려면 계정 수정 페이지를 이용해 주세요.";
  public static final String NO_ORDERS = "아직 주문하신 내역이 없어요. 마음에 드는 반려동물을 찾으면 장바구니에 담아 주문해 보세요.";

  public static String ordersIntro(int count) {
    return "회원님의 최근 주문 내역이에요. (최근 " + count + "건)";
  }

  public static String orderStatus(String code) {
    if (code == null || code.isBlank()) {
      return "확인 중";
    }
    return "P".equals(code) ? "주문 접수" : code;
  }

  public static String quizResult(boolean taken, int quizCount, int firstTryCount) {
    return taken ? " (퀴즈 " + quizCount + "문제 중 " + firstTryCount + "문제 한 번에 정답)" : " (퀴즈 기록 없음)";
  }

  // ---- 동물 정보 ----

  public static final String CARE_DISCLAIMER = "※ 공개 자료를 요약한 일반 정보예요. 건강 문제는 꼭 수의사와 상담하세요.";

  // ---- 퀴즈 / 후기 ----

  /** 로그인 후: 퀴즈 안내 + 퀴즈 링크. */
  public static final String QUIZ_GUIDE = "장바구니에 담고 결제 시 동물별 3문제 퀴즈가 나와요!";
  /** 로그인 전: 결제(주문)는 로그인해야 할 수 있어서 로그인부터 안내한다. */
  public static final String QUIZ_GUIDE_BEFORE_LOGIN = "퀴즈는 결제할 때 나와서 먼저 로그인이 필요해요.\n로그인한 뒤 장바구니에 담고 결제하면 동물별 3문제 퀴즈가 나와요!";
  public static final String REVIEW_COMING_SOON = "구매자 후기 질문 기능은 준비 중이에요. 곧 실제 구매자 후기를 근거로 답해드릴게요!";

  // ---- 입력 검사 (ChatInputGuard) ----

  public static final String BLOCKED_INJECTION = "챗봇의 규칙이나 설정을 바꾸려는 요청에는 답할 수 없어요. 반려동물이나 상품에 대해 물어봐 주세요.";
  public static final String BLOCKED_SECRET = "API 키, 비밀번호, 개인정보 같은 민감한 정보는 알려드릴 수 없어요.";
  public static final String BLOCKED_CODE = "질문에 코드나 특수한 명령어가 들어 있어 처리할 수 없어요. 일반 문장으로 질문해 주세요.";
  public static final String TOO_MANY = "질문 속도가 너무 빨라요. 1분 후 다시 질문해 주세요.";

  public static String tooLong(int maxLength) {
    return "질문이 너무 길어요. " + maxLength + "자 이내로 줄여서 물어봐 주세요.";
  }

  // ---- 링크 이름 ----

  public static final String LINK_LOGIN = "로그인하러 가기 →";
  public static final String LINK_CART = "장바구니 보기 →";
  public static final String LINK_CHECKOUT = "결제하기 →";
  public static final String LINK_QUIZ = "퀴즈 풀러 가기 →";
  public static final String LINK_ACCOUNT_EDIT = "계정 정보 수정 →";
  public static final String LINK_ORDER_LIST = "내 주문 목록 보기 →";
  public static final String LINK_LATEST_ORDER = "가장 최근 주문 보기 →";

  // ---- 형식 ----

  /** 18.5 → "$18.50" */
  public static String price(BigDecimal value) {
    return value == null ? "-" : "$" + value.setScale(2, RoundingMode.HALF_UP).toPlainString();
  }

}
