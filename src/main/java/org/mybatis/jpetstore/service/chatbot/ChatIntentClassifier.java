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

import java.util.List;
import java.util.Locale;

import org.springframework.stereotype.Service;

/**
 * 사용자 질문을 보고 어느 기능(상품 상담 / 퀴즈 안내 / 구매자 후기 질문 / 가격·남은 수량 / 키우는 법·먹이·특징·병)으로 보낼지 정한다.
 * <p>
 * 키워드 규칙 기반이라 API 호출이 없고 결과가 예측 가능하다. 키워드에 걸리지 않으면 상품 상담으로 보낸다. 규칙으로 부족해지면 의도 예시 문장을 임베딩해 두고 질문과의 유사도로 분류하는 방식으로 바꿀 수
 * 있다.
 */
@Service
public class ChatIntentClassifier {

  public enum Intent {
    /** 상품 추천/상담 (기본값). */
    PRODUCT,
    /** 퀴즈 안내 (장바구니 결제 시 동물별 3~4문제, /quiz). */
    QUIZ,
    /** 구매자 후기 질문. */
    REVIEW,
    /** 가격/남은 수량 질문 → 품목별 가격, 수량을 알려주고 장바구니에 담을지 묻는다. */
    PRICE_STOCK,
    /** 동물 종류별 키우는 법 / 먹이 / 특징 / 잘 걸리는 병. 동물을 특정하지 못하면 상품 추천으로 넘어간다. */
    CARE,
    /** 로그인한 사용자 본인의 구매 내역 / 계정 정보. */
    MY_ACCOUNT,
    /** 장바구니에 담은 내역 (로그인 전/후로 안내가 다르다). */
    CART,
    /** 병 진단 / 증상 / 응급 / 죽음 → 동물병원, 수의사 상담 안내만 (상품 추천 없음). */
    EMERGENCY,
    /** 환불 / 교환 / 반품 → 상담사 전화 연결 안내. */
    REFUND,
    /** 사람 음식 / 위험한 음식을 먹여도 되는지, 먹었을 때 ({@link PetFoodSafety}). */
    FOOD_SAFETY
  }

  /**
   * 응급 상황이나 지금 아픈 증상을 말하는 표현. 이런 질문에는 동물 정보나 상품 추천 대신 동물병원으로 안내한다. "아파트"처럼 다른 낱말 안에 들어 있는 경우를 피하려고 활용형으로 적는다.
   */
  private static final List<String> EMERGENCY_KEYWORDS = List.of("응급", "위급", "위독", "죽었", "죽어", "죽을", "죽음", "죽은", "사망",
      "무지개다리", "숨을안쉬", "숨이멎", "호흡곤란", "숨을못", "숨을잘못", "숨쉬기힘", "헐떡", "경련", "발작", "쓰러", "기절", "의식이없", "피를", "피가나", "피가났",
      "출혈", "혈변", "혈뇨", "토해", "토했", "토를", "구토", "설사", "기침", "열이나", "열이있", "아파요", "아파해", "아파하", "아파서", "아픈것같", "아픈거같",
      "아픈가", "아픈데", "다쳤", "다친", "골절", "부러졌", "절뚝", "절룩", "마비", "못걸", "못일어", "밥을안먹", "사료를안먹", "아무것도안먹", "먹지않아", "식욕이없",
      "기운이없", "축처", "중독", "독을");

  /** 진단을 묻는 표현. "잘 걸리는 병 증상" 같은 품종 정보 질문은 키우는 법·병 정보(CARE)로 둔다. */
  private static final List<String> DIAGNOSIS_KEYWORDS = List.of("진단", "증상", "무슨병", "어디가아", "병에걸린", "병걸린", "병인가", "병인지",
      "아픈건가");

  /** "잘 걸리는 병", "유전병"처럼 품종 정보를 묻는 말. */
  private static final List<String> BREED_HEALTH_WORDS = List.of("잘걸리", "걸리기쉬", "걸리는병", "흔한병", "유전", "주의할병", "조심할병");

  private static final List<String> REFUND_KEYWORDS = List.of("환불", "교환", "반품", "주문취소", "결제취소", "구매취소", "취소하고싶", "돌려보내",
      "되돌려", "파양", "refund", "exchange");

  /** "퀴즈"라는 말이 있을 때만 퀴즈 안내. "강아지 테스트", "고양이 병 진단"처럼 다른 말로는 퀴즈로 보내지 않는다. */
  private static final List<String> QUIZ_KEYWORDS = List.of("퀴즈", "quiz");

  private static final List<String> REVIEW_KEYWORDS = List.of("후기", "리뷰", "review", "구매평", "상품평", "사용기", "평점", "별점",
      "구매자", "구매한사람", "산사람", "키워본사람", "키워보신", "써본", "써보신");

  /** "얼마"는 "얼마나 커요?"와 구분하려고 따로 본다. */
  private static final List<String> PRICE_STOCK_KEYWORDS = List.of("가격", "값", "재고", "수량", "남았", "남은", "남아있", "몇마리",
      "품절", "price", "stock", "howmuch");

  /** "내/제" 같은 본인을 가리키는 말과 함께 써야 하는 것들 위주로 둔다 ("구매한 사람 후기"는 후기 질문). */
  private static final List<String> MY_ACCOUNT_KEYWORDS = List.of("주문내역", "구매내역", "주문이력", "구매이력", "구매기록", "주문기록", "내주문",
      "제주문", "나의주문", "내가주문", "제가주문", "주문했던", "주문한거", "주문한것", "내가산", "제가산", "내가구매", "제가구매", "구매했던", "샀던", "주문상태", "배송상태",
      "배송조회", "주문번호", "내정보", "나의정보", "제정보", "내계정", "제계정", "계정정보", "회원정보", "내주소", "제주소", "내이메일", "제이메일", "내연락처", "제연락처",
      "내전화", "제전화", "내프로필", "제프로필", "myorder", "orderhistory");

  private static final List<String> CART_KEYWORDS = List.of("장바구니", "카트", "cart");

  /** "푸들 장바구니에 담아줘"는 내역이 아니라 담고 싶다는 뜻 → 가격/수량과 [장바구니 담기] 버튼을 보여준다. */
  private static final List<String> ADD_TO_CART_WORDS = List.of("담아줘", "담아주세요", "넣어줘", "넣어주세요", "담을래", "담고싶");

  /** "왜 키우기 좋아?", "장점이 뭐야?" → 동물 특징을 근거로 이유를 답한다 (키우는 법·특징 질문으로 처리). */
  static final List<String> REASON_WORDS = List.of("왜", "이유", "장점", "어째서", "좋은점");

  public Intent classify(String message) {
    if (message == null) {
      return Intent.PRODUCT;
    }
    String normalized = message.toLowerCase(Locale.ROOT).replaceAll("\\s+", "");
    // 아프거나 위급한 상황이 가장 먼저: 챗봇이 판단하지 않고 동물병원으로 안내한다
    if (isEmergency(normalized)) {
      return Intent.EMERGENCY;
    }
    if (containsAny(normalized, REFUND_KEYWORDS)) {
      return Intent.REFUND;
    }
    if (containsAny(normalized, CART_KEYWORDS)) {
      return containsAny(normalized, ADD_TO_CART_WORDS) ? Intent.PRICE_STOCK : Intent.CART;
    }
    // 본인 구매 내역/정보 질문이 가장 구체적이라 먼저 본다 ("내가 산 푸들 퀴즈 결과" → 내 구매 내역)
    if (containsAny(normalized, MY_ACCOUNT_KEYWORDS)) {
      return Intent.MY_ACCOUNT;
    }
    // 후기를 먼저 본다: "퀴즈 후기 알려줘" 같은 질문은 후기 질문으로 보는 게 자연스럽다
    if (containsAny(normalized, REVIEW_KEYWORDS)) {
      return Intent.REVIEW;
    }
    if (containsAny(normalized, QUIZ_KEYWORDS)) {
      return Intent.QUIZ;
    }
    if (PetFoodSafety.isFoodSafetyQuestion(normalized)) {
      return Intent.FOOD_SAFETY;
    }
    if (containsAny(normalized, PRICE_STOCK_KEYWORDS) || normalized.replace("얼마나", "").contains("얼마")) {
      return Intent.PRICE_STOCK;
    }
    if (containsAny(normalized, PetCareService.INTENT_KEYWORDS) || containsAny(normalized, REASON_WORDS)) {
      return Intent.CARE;
    }
    return Intent.PRODUCT;
  }

  private static boolean isEmergency(String normalized) {
    if (containsAny(normalized, EMERGENCY_KEYWORDS)) {
      return true;
    }
    return containsAny(normalized, DIAGNOSIS_KEYWORDS) && !containsAny(normalized, BREED_HEALTH_WORDS);
  }

  private static boolean containsAny(String text, List<String> keywords) {
    for (String keyword : keywords) {
      if (text.contains(keyword)) {
        return true;
      }
    }
    return false;
  }

}
