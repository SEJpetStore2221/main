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

  /** AI 연결 실패. 내부 오류 내용(API 키, HTTP 코드 등)은 로그에만 남기고 사용자에게는 이 문구만 보여준다. */
  public static final String AI_UNAVAILABLE = "지금은 AI 상담 연결이 원활하지 않아요. 잠시 후 다시 질문해 주세요.";
  /** 그 밖의 예상하지 못한 오류. */
  public static final String UNEXPECTED_ERROR = "답변을 준비하다 문제가 생겼어요. 잠시 후 다시 질문해 주세요.";

  // ---- 응급 / 진단 / 증상 / 죽음 (상품 추천 없이 동물병원·수의사 안내만) ----

  public static final String EMERGENCY = "🚨 지금 바로 가까운 동물병원(야간이면 24시 동물병원)으로 데려가 주세요.\n"
      + "아픈 증상이나 병의 진단은 챗봇이 판단할 수 없고, 빨리 진료받을수록 안전해요.\n" + "• 병원에 가기 전 전화로 증상을 먼저 알려 주면 도착하자마자 진료받기 쉬워요.\n"
      + "• 사람 약을 먹이거나 억지로 토하게 하지 마세요.\n" + "• 언제부터, 어떤 증상이 있었는지 메모해 가면 진료에 도움이 돼요.\n" + "급하지 않아 보여도 꼭 수의사와 상담해 보세요.";

  public static final String DEATH = "많이 놀라고 마음이 아프시겠어요.\n"
      + "혹시 아직 숨을 쉬거나 조금이라도 반응이 있다면 지금 바로 가까운 동물병원(24시 동물병원)으로 데려가 주세요.\n"
      + "아이를 떠나보낸 뒤의 절차(장례 등)나 궁금한 점도 다니던 동물병원 수의사와 상담하면 안내받을 수 있어요.";

  public static final String LINK_FIND_HOSPITAL = "가까운 24시 동물병원 찾기 →";
  /** 지도 검색 "24시 동물병원" (네이버 지도). */
  public static final String FIND_HOSPITAL_URL = "https://map.naver.com/p/search/24%EC%8B%9C%20%EB%8F%99%EB%AC%BC%EB%B3%91%EC%9B%90";

  // ---- 환불 / 교환 / 반품 ----

  /** 고객센터 번호. ※ 예시용 가상 번호이므로 실제 운영 시 진짜 번호로 바꿔야 한다. */
  public static final String SUPPORT_PHONE = "1670-4827";
  public static final String SUPPORT_HOURS = "평일 10:00~18:00, 점심 12:00~13:00, 주말·공휴일 휴무";

  public static final String REFUND = "환불·교환·반품은 생명이 있는 반려동물이라 상담사가 직접 확인하고 도와드려요.\n" + "📞 고객센터 " + SUPPORT_PHONE
      + " (" + SUPPORT_HOURS + ")로 전화해 주세요.\n" + "주문 번호와 동물의 현재 상태를 알려 주시면 더 빨리 안내받을 수 있어요.\n"
      + "동물이 아파 보인다면 상담 전에 먼저 가까운 동물병원에서 진료받아 주세요.";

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
  public static final String CART_CHECKOUT_QUIZ = "결제하기를 누르면 담은 동물마다 3~4문제씩 퀴즈가 나오고, 통과하면 주문할 수 있어요.";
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
    return taken ? " (퀴즈 " + quizCount + "문제 중 " + firstTryCount + "문제를 한 번에 맞췄어요)" : " (퀴즈 기록 없음)";
  }

  // ---- 동물 정보 ----

  public static final String CARE_DISCLAIMER = "※ 공개 자료를 요약한 일반 정보예요. 건강 문제는 꼭 수의사와 상담하세요.";

  // ---- 사람 음식 / 위험한 음식 (PetFoodSafety) ----

  public static final String FOOD_ASK_ANIMAL = "어떤 동물에게 먹이려는지 알려주시면 그 동물에 맞게 알려드릴게요. 예) 강아지 포도 먹여도 돼?";
  public static final String FOOD_GENERAL = "사람 음식은 대부분의 반려동물에게 권하지 않아요. "
      + "특히 초콜릿, 포도·건포도, 양파·마늘, 자일리톨(무설탕 껌·사탕), 술, 카페인, 아보카도는 여러 동물에게 위험해요.";
  public static final String FOOD_ATE_TOXIC = "🚨 해로운 음식을 먹었다면 양이 적고 지금은 괜찮아 보여도 바로 가까운 동물병원으로 가 주세요.\n"
      + "억지로 토하게 하지 말고, 무엇을 언제 얼마나 먹었는지 알려 주면 진료에 도움이 돼요 (포장지가 있으면 챙겨 가세요).";
  public static final String FOOD_ATE_CAUTION = "조금 먹었다면 우선 상태를 지켜봐 주세요. 구토·설사·기운 없음 같은 변화가 보이면 바로 가까운 동물병원으로 가 주세요.";
  public static final String FOOD_ATE_HUMAN = "사람 음식은 양념(소금·설탕·양파·마늘)이 들어 있으면 해로울 수 있어요. "
      + "이상한 모습이 보이면 바로 가까운 동물병원으로 가 주세요.";
  public static final String FOOD_NOT_HUMAN = "사람 음식이나 다른 동물의 먹이는 주지 않는 게 좋아요.";
  public static final String FOOD_SAFE_NOTE = "양념 없이 익히거나 씻어서, 아주 조금만 간식으로 주세요. 주식은 전용 사료·먹이가 좋아요.";

  // ---- 퀴즈 / 후기 ----

  /** 로그인 후: 퀴즈 안내 + 퀴즈 링크. */
  public static final String QUIZ_GUIDE = "장바구니에 담고 결제 시 동물별 3~4문제 퀴즈가 나와요!";
  /** 로그인 전: 결제(주문)는 로그인해야 할 수 있어서 로그인부터 안내한다. */
  public static final String QUIZ_GUIDE_BEFORE_LOGIN = "퀴즈는 결제할 때 나와서 먼저 로그인이 필요해요.\n로그인한 뒤 장바구니에 담고 결제하면 동물별 3~4문제 퀴즈가 나와요!";
  /** 후기 질문인데 어떤 상품인지 알 수 없을 때 (상품 페이지가 아니고 동물 이름도 없음). */
  public static final String ASK_WHICH_REVIEW = "어떤 동물의 후기가 궁금하신가요? 상품 페이지에서 물어보시거나 '푸들 후기 어때?'처럼 동물 이름을 넣어 주세요.";

  /** 후기를 누가 쓸 수 있는지 (ReviewService.addReview 가 검사하는 규칙). Claude 근거 자료와 쓰는 법 안내에 함께 쓴다. */
  public static final String REVIEW_RULE = "후기는 그 동물을 구매한 회원만 상품당 하나씩 쓸 수 있어요.";

  /** "리뷰 어떻게 써?", "내 리뷰 지워줘" 같은 쓰기/삭제 방법 질문. */
  public static final String REVIEW_HOW_TO = REVIEW_RULE + "\n• 쓰기: 로그인한 뒤 구매한 동물의 상품 페이지 아래 [리뷰 쓰기]에서 별점과 내용을 남겨 주세요."
      + "\n• 삭제: 같은 페이지의 리뷰 목록에서 내 리뷰 옆 [삭제] 버튼을 누르면 돼요. 고치고 싶으면 삭제한 뒤 다시 써 주세요.";

  public static String noReviews(String name) {
    return "아직 " + name + " 후기가 없어요. 구매하신 분이 후기를 남기면 알려드릴게요!";
  }

  /** 예) [푸들] 평균 별점 4.3점 (후기 12개). */
  public static String reviewSummary(String name, Double average, int count) {
    String star = average == null ? "-" : BigDecimal.valueOf(average).setScale(1, RoundingMode.HALF_UP).toPlainString();
    return "[" + name + "] 평균 별점 " + star + "점 (후기 " + count + "개)";
  }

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
