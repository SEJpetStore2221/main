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

import org.mybatis.jpetstore.domain.Quiz;
import org.mybatis.jpetstore.mapper.QuizMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 구매 전 퀴즈(기본 문제)의 정답과 해설을 챗봇 답변의 근거 자료로 쓴다.
 * <p>
 * 퀴즈에는 {@link PetCareGuide} 에 없는 사실(수명, 원산지, 출산, 코골이 같은 증상, 독이 되는 식물 등)이 동물마다 10개씩 들어 있다. 챗봇이 같은 사실로 답하면 퀴즈와 챗봇의 설명이
 * 어긋나지 않고, 퀴즈를 고치면 챗봇 답도 함께 바뀐다. 후기로 만든 AI 문제는 넣지 않는다 (검수된 기본 문제만).
 */
final class QuizFacts {

  private static final Logger log = LoggerFactory.getLogger(QuizFacts.class);

  /** [참고 정보]에서 퀴즈 사실 앞에 붙이는 제목. */
  static final String HEADING = "이 가게 구매 전 퀴즈의 정답과 해설 (확인된 사실):";

  private QuizFacts() {
  }

  /**
   * 한 상품의 퀴즈 사실. "- 질문 → 정답 (해설)" 한 줄씩. 퀴즈가 없거나 읽지 못하면 빈 문자열.
   *
   * @param quizMapper
   *          null 이면 빈 문자열 (단위 테스트에서 퀴즈 없이 만든 서비스)
   */
  static String of(QuizMapper quizMapper, String productId) {
    if (quizMapper == null || productId == null) {
      return "";
    }
    List<Quiz> quizzes;
    try {
      quizzes = quizMapper.getQuizListByProduct(productId);
    } catch (RuntimeException e) {
      // 퀴즈를 못 읽어도 돌봄 정보만으로 답할 수 있다
      log.warn("Quiz facts unavailable for {}: {}", productId, e.toString());
      return "";
    }
    StringBuilder facts = new StringBuilder();
    for (Quiz quiz : quizzes == null ? List.<Quiz>of() : quizzes) {
      String answer = correctChoice(quiz);
      if (quiz.getQuestion() == null || answer == null) {
        continue;
      }
      facts.append("- ").append(quiz.getQuestion().strip()).append(" → ").append(answer.strip());
      if (quiz.getExplanation() != null && !quiz.getExplanation().isBlank()) {
        facts.append(" (").append(quiz.getExplanation().strip()).append(')');
      }
      facts.append('\n');
    }
    return facts.toString();
  }

  private static String correctChoice(Quiz quiz) {
    List<String> choices = quiz.getChoices();
    int answer = quiz.getAnswer();
    if (answer < 1 || answer > choices.size()) {
      return null;
    }
    String choice = choices.get(answer - 1);
    return choice == null || choice.isBlank() ? null : choice;
  }

}
