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
 * 사용자 질문을 보고 어느 기능(상품 상담 / 입양 전 퀴즈 / 구매자 후기 질문 / 가격·남은 수량)으로 보낼지 정한다.
 * <p>
 * 키워드 규칙 기반이라 API 호출이 없고 결과가 예측 가능하다. 키워드에 걸리지 않으면 상품 상담으로 보낸다. 규칙으로 부족해지면 의도 예시 문장을 임베딩해 두고 질문과의 유사도로 분류하는 방식으로 바꿀 수
 * 있다.
 */
@Service
public class ChatIntentClassifier {

  public enum Intent {
    /** 상품 추천/상담 (기본값). */
    PRODUCT,
    /** 입양 전 퀴즈. */
    QUIZ,
    /** 구매자 후기 질문. */
    REVIEW,
    /** 가격/남은 수량 질문 → 품목별 가격, 수량을 알려주고 장바구니에 담을지 묻는다. */
    PRICE_STOCK
  }

  /** 공백을 지운 뒤 비교한다 ("입양 전"/"입양전" 모두 매칭). */
  private static final List<String> QUIZ_KEYWORDS = List.of("퀴즈", "quiz", "테스트", "자가진단", "진단", "입양전", "입양준비", "키울자격",
      "키울준비", "키울수있을까", "키울수있을지", "키워도될까", "준비가됐", "준비가되었");

  private static final List<String> REVIEW_KEYWORDS = List.of("후기", "리뷰", "review", "구매평", "상품평", "사용기", "평점", "별점",
      "구매자", "구매한사람", "산사람", "키워본사람", "키워보신", "써본", "써보신");

  /** "얼마"는 "얼마나 커요?"와 구분하려고 따로 본다. */
  private static final List<String> PRICE_STOCK_KEYWORDS = List.of("가격", "값", "재고", "수량", "남았", "남은", "남아있", "몇마리",
      "품절", "price", "stock", "howmuch");

  public Intent classify(String message) {
    if (message == null) {
      return Intent.PRODUCT;
    }
    String normalized = message.toLowerCase(Locale.ROOT).replaceAll("\\s+", "");
    // 후기를 먼저 본다: "입양 전 후기 알려줘" 같은 질문은 후기 질문으로 보는 게 자연스럽다
    if (containsAny(normalized, REVIEW_KEYWORDS)) {
      return Intent.REVIEW;
    }
    if (containsAny(normalized, QUIZ_KEYWORDS)) {
      return Intent.QUIZ;
    }
    if (containsAny(normalized, PRICE_STOCK_KEYWORDS) || normalized.replace("얼마나", "").contains("얼마")) {
      return Intent.PRICE_STOCK;
    }
    return Intent.PRODUCT;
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
