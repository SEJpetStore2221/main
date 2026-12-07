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
package org.mybatis.jpetstore.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mybatis.jpetstore.domain.Quiz;
import org.mybatis.jpetstore.domain.QuizResult;
import org.mybatis.jpetstore.mapper.QuizMapper;
import org.mybatis.jpetstore.mapper.QuizResultMapper;

@ExtendWith(MockitoExtension.class)
class QuizServiceTest {

  @Mock
  private QuizMapper quizMapper;

  @Mock
  private QuizResultMapper quizResultMapper;

  @InjectMocks
  private QuizService quizService;

  @Test
  void createQuizPicksThreeDifferentQuestionsForOneAnimal() {
    when(quizMapper.getQuizListByProduct("FI-FW-02")).thenReturn(quizList("FI-FW-02", 10));

    List<Quiz> quiz = quizService.createQuiz(List.of("FI-FW-02"));

    assertThat(quiz).hasSize(QuizService.QUESTIONS_PER_ANIMAL);
    assertThat(quiz).extracting(Quiz::getQuizId).doesNotHaveDuplicates();
  }

  @Test
  void createQuizAsksThreeQuestionsAboutEveryAnimalInCart() {
    when(quizMapper.getQuizListByProduct("FI-FW-02")).thenReturn(quizList("FI-FW-02", 10));
    when(quizMapper.getQuizListByProduct("K9-BD-01")).thenReturn(quizList("K9-BD-01", 10));
    when(quizMapper.getQuizListByProduct("AV-SB-02")).thenReturn(quizList("AV-SB-02", 10));

    List<Quiz> quiz = quizService.createQuiz(List.of("AV-SB-02", "FI-FW-02", "K9-BD-01"));

    assertThat(quiz).hasSize(9);
    assertThat(quiz).extracting(Quiz::getQuizId).doesNotHaveDuplicates();
    // grouped by animal, in cart order
    assertThat(quiz).extracting(Quiz::getProductId).containsExactly("AV-SB-02", "AV-SB-02", "AV-SB-02", "FI-FW-02",
        "FI-FW-02", "FI-FW-02", "K9-BD-01", "K9-BD-01", "K9-BD-01");
  }

  @Test
  void createQuizRejectsMissingQuestions() {
    when(quizMapper.getQuizListByProduct("NO-QUIZ")).thenReturn(List.of());
    org.assertj.core.api.Assertions.assertThatThrownBy(() -> quizService.createQuiz(List.of("NO-QUIZ")))
        .isInstanceOf(org.springframework.web.server.ResponseStatusException.class);
  }

  @Test
  void createQuizRequiresThreeBaseQuestions() {
    when(quizMapper.getQuizListByProduct("FI-FW-02")).thenReturn(quizList("FI-FW-02", 2));
    org.assertj.core.api.Assertions.assertThatThrownBy(() -> quizService.createQuiz(List.of("FI-FW-02")))
        .isInstanceOf(org.springframework.web.server.ResponseStatusException.class);
  }

  @Test
  void returningBuyerGetsQuestionsNotAskedBeforeFirst() {
    List<Quiz> base = quizList("FI-FW-02", 5);
    when(quizMapper.getQuizListByProduct("FI-FW-02")).thenReturn(base);
    // the first three questions were asked in an earlier order
    when(quizResultMapper.getAnsweredQuizIdList("j2ee", "FI-FW-02"))
        .thenReturn(List.of(id(base, 0), id(base, 1), id(base, 2)));

    for (int run = 0; run < 20; run++) {
      List<Integer> picked = ids(quizService.createQuiz(List.of("FI-FW-02"), "j2ee"));

      assertThat(picked).hasSize(3).doesNotHaveDuplicates().contains(id(base, 3), id(base, 4));
    }
  }

  @Test
  void whenEveryQuestionWasAskedTheLeastAskedOnesComeBack() {
    List<Quiz> base = quizList("FI-FW-02", 4);
    when(quizMapper.getQuizListByProduct("FI-FW-02")).thenReturn(base);
    // questions 1 and 2 were asked twice, 3 and 4 once
    when(quizResultMapper.getAnsweredQuizIdList("j2ee", "FI-FW-02"))
        .thenReturn(List.of(id(base, 0), id(base, 1), id(base, 2), id(base, 3), id(base, 0), id(base, 1)));

    for (int run = 0; run < 20; run++) {
      List<Integer> picked = ids(quizService.createQuiz(List.of("FI-FW-02"), "j2ee"));

      assertThat(picked).hasSize(3).doesNotHaveDuplicates().contains(id(base, 2), id(base, 3));
    }
  }

  @Test
  void reviewBasedQuestionIsAlsoPickedFromOnesNotAskedBefore() {
    List<Quiz> base = quizList("FI-FW-02", 3);
    List<Quiz> review = quizList("REVIEW", 2);
    when(quizMapper.getQuizListByProduct("FI-FW-02")).thenReturn(base);
    when(quizMapper.getReviewQuizListByProduct("FI-FW-02")).thenReturn(review);
    // every base question and the first review question were asked before
    when(quizResultMapper.getAnsweredQuizIdList("j2ee", "FI-FW-02"))
        .thenReturn(List.of(id(base, 0), id(base, 1), id(base, 2), id(review, 0)));

    for (int run = 0; run < 20; run++) {
      List<Integer> picked = ids(quizService.createQuiz(List.of("FI-FW-02"), "j2ee"));

      // base questions run out, so the asked ones are reused; the review question is the new one
      assertThat(picked).hasSize(4).containsExactlyInAnyOrder(id(base, 0), id(base, 1), id(base, 2), id(review, 1));
    }
  }

  @Test
  void quizWithoutSignedInUserDoesNotLookAtHistory() {
    when(quizMapper.getQuizListByProduct("FI-FW-02")).thenReturn(quizList("FI-FW-02", 5));

    assertThat(quizService.createQuiz(List.of("FI-FW-02"), null)).hasSize(3);

    verify(quizResultMapper, never()).getAnsweredQuizIdList(org.mockito.ArgumentMatchers.any(),
        org.mockito.ArgumentMatchers.any());
  }

  private static int id(List<Quiz> quizList, int index) {
    return quizList.get(index).getQuizId();
  }

  private static List<Integer> ids(List<Quiz> quizList) {
    List<Integer> ids = new ArrayList<>();
    for (Quiz quiz : quizList) {
      ids.add(quiz.getQuizId());
    }
    return ids;
  }

  private static List<Quiz> quizList(String productId, int count) {
    List<Quiz> quizList = new ArrayList<>();
    for (int i = 1; i <= count; i++) {
      Quiz quiz = new Quiz();
      quiz.setQuizId(productId.hashCode() + i);
      quiz.setProductId(productId);
      quiz.setAnswer(1);
      quizList.add(quiz);
    }
    return quizList;
  }

  @Test
  void saveQuizResultsInsertsEveryResult() {
    List<Quiz> quizList = quizList("FI-FW-02", 2);
    QuizResult first = new QuizResult(1000, quizList.get(0), List.of());
    QuizResult second = new QuizResult(1000, quizList.get(1), List.of(3));

    quizService.saveQuizResults(List.of(first, second));

    verify(quizResultMapper).insertQuizResult(first);
    verify(quizResultMapper).insertQuizResult(second);
  }

  @Test
  void emptyCheckoutAnswersHaveExplicitInvalidQuizType() {
    org.assertj.core.api.Assertions
        .assertThatThrownBy(() -> quizService.validateForCheckout(java.util.Set.of("FI-SW-01"), java.util.List.of()))
        .isInstanceOf(InvalidCheckoutQuizException.class);
  }
}
