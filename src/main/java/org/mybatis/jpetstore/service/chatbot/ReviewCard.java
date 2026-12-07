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

import java.time.format.DateTimeFormatter;

import org.mybatis.jpetstore.domain.Review;

/**
 * 챗봇 화면에 상자로 보여줄 후기 하나. 작성자(회원 아이디)는 넣지 않는다: 챗봇으로 회원별 후기를 추적하지 못하게 한다.
 */
public class ReviewCard {

  /** 상자에 보여줄 최대 글자 수. 넘으면 뒤를 "…"로 줄인다 (화면에서도 몇 줄 넘으면 줄인다). */
  static final int MAX_CONTENT_LENGTH = 150;

  private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

  private final String productId;
  private final String productName;
  private final int star;
  private final String content;
  private final String date;

  ReviewCard(String productId, String productName, int star, String content, String date) {
    this.productId = productId;
    this.productName = productName;
    this.star = star;
    this.content = content;
    this.date = date;
  }

  /** 후기 → 상자. 줄바꿈과 연속 공백은 하나로 합치고, 길면 줄인다. */
  static ReviewCard of(Review review, String productName) {
    String text = review.getContent() == null ? "" : review.getContent().replaceAll("\\s+", " ").strip();
    if (text.length() > MAX_CONTENT_LENGTH) {
      text = text.substring(0, MAX_CONTENT_LENGTH).strip() + "…";
    }
    String date = review.getCreatedAt() == null ? "" : review.getCreatedAt().format(DATE);
    return new ReviewCard(review.getProductId(), productName, review.getStar(), text, date);
  }

  public String getProductId() {
    return productId;
  }

  public String getProductName() {
    return productName;
  }

  public int getStar() {
    return star;
  }

  public String getContent() {
    return content;
  }

  public String getDate() {
    return date;
  }

}
