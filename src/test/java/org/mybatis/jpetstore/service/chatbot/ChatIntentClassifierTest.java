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

import org.junit.jupiter.api.Test;
import org.mybatis.jpetstore.service.chatbot.ChatIntentClassifier.Intent;

class ChatIntentClassifierTest {

  private final ChatIntentClassifier classifier = new ChatIntentClassifier();

  @Test
  void productQuestions() {
    assertThat(classifier.classify("조용하고 키우기 쉬운 동물 추천해줘")).isEqualTo(Intent.PRODUCT);
    assertThat(classifier.classify("물에 사는 애완동물")).isEqualTo(Intent.PRODUCT);
    // "입양"만으로는 퀴즈로 보지 않는다
    assertThat(classifier.classify("강아지 입양하고 싶어")).isEqualTo(Intent.PRODUCT);
  }

  @Test
  void quizQuestions() {
    assertThat(classifier.classify("입양 전 퀴즈 해볼래")).isEqualTo(Intent.QUIZ);
    assertThat(classifier.classify("입양전 테스트")).isEqualTo(Intent.QUIZ);
    assertThat(classifier.classify("제가 강아지를 키울 준비가 됐을까요?")).isEqualTo(Intent.QUIZ);
    assertThat(classifier.classify("QUIZ 시작")).isEqualTo(Intent.QUIZ);
  }

  @Test
  void reviewQuestions() {
    assertThat(classifier.classify("이 상품 후기 알려줘")).isEqualTo(Intent.REVIEW);
    assertThat(classifier.classify("리뷰 보여줘")).isEqualTo(Intent.REVIEW);
    assertThat(classifier.classify("실제로 키워본 사람들은 시끄럽다고 하나요?")).isEqualTo(Intent.REVIEW);
    // 후기와 퀴즈 키워드가 같이 있으면 후기
    assertThat(classifier.classify("입양 전 후기 알려줘")).isEqualTo(Intent.REVIEW);
  }

  @Test
  void priceAndStockQuestions() {
    assertThat(classifier.classify("푸들 가격 얼마야?")).isEqualTo(Intent.PRICE_STOCK);
    assertThat(classifier.classify("이거 얼마예요")).isEqualTo(Intent.PRICE_STOCK);
    assertThat(classifier.classify("금붕어 몇 마리 남았어?")).isEqualTo(Intent.PRICE_STOCK);
    assertThat(classifier.classify("재고 있나요")).isEqualTo(Intent.PRICE_STOCK);
    // "얼마나"는 가격 질문이 아니다
    assertThat(classifier.classify("불독은 얼마나 커요?")).isEqualTo(Intent.PRODUCT);
  }

  @Test
  void blankGoesToProduct() {
    assertThat(classifier.classify(null)).isEqualTo(Intent.PRODUCT);
    assertThat(classifier.classify("")).isEqualTo(Intent.PRODUCT);
  }

}
