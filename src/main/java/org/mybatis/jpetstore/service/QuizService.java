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

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.mybatis.jpetstore.domain.PurchasedAnimal;
import org.mybatis.jpetstore.domain.Quiz;
import org.mybatis.jpetstore.domain.QuizResult;
import org.mybatis.jpetstore.mapper.QuizMapper;
import org.mybatis.jpetstore.mapper.QuizResultMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Picks the pre-purchase quiz questions for the animals in a cart.
 */
@Service
public class QuizService {

  /** Number of questions asked about each animal (product) in the cart. */
  public static final int QUESTIONS_PER_ANIMAL = 3;

  private final QuizMapper quizMapper;
  private final QuizResultMapper quizResultMapper;
  private ReviewQuizCandidateService reviewQuizCandidates;

  @org.springframework.beans.factory.annotation.Autowired
  public void setReviewQuizCandidates(ReviewQuizCandidateService value) {
    reviewQuizCandidates = value;
  }

  public QuizService(QuizMapper quizMapper, QuizResultMapper quizResultMapper) {
    this.quizMapper = quizMapper;
    this.quizResultMapper = quizResultMapper;
  }

  public List<Quiz> getQuizListByProduct(String productId) {
    return quizMapper.getQuizListByProduct(productId);
  }

  /**
   * Picks {@link #QUESTIONS_PER_ANIMAL} random questions for each product in the cart, grouped by product in the given
   * order. Each product requires at least three base questions. One current approved review-based question is added
   * when available.
   *
   * @param productIds
   *          the product ids in the cart
   *
   * @return the questions (empty if none of the products has a quiz)
   */
  @Transactional
  public List<Quiz> createQuiz(Collection<String> productIds) {
    return createQuiz(productIds, null);
  }

  /**
   * Same as {@link #createQuiz(Collection)}, but for a returning buyer: questions the user has not answered in earlier
   * orders of the same animal come first. Once every question has been asked, the ones asked the fewest times are
   * reused, so the quiz is never short. Base and review-based questions are chosen this way separately.
   *
   * @param productIds
   *          the product ids in the cart
   * @param username
   *          the signed-in user, or null for no history
   *
   * @return the questions
   */
  @Transactional
  public List<Quiz> createQuiz(Collection<String> productIds, String username) {
    List<Quiz> picked = new ArrayList<>();
    for (String productId : productIds) {
      List<Quiz> quizList = quizMapper.getQuizListByProduct(productId);
      if (quizList.size() < QUESTIONS_PER_ANIMAL)
        throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.CONFLICT,
            "기본 퀴즈가 3개 이상 준비되지 않은 상품이 있습니다.");
      Map<Integer, Integer> askedCounts = getAskedCounts(username, productId);
      picked.addAll(pickLeastAsked(quizList, askedCounts, QUESTIONS_PER_ANIMAL));
      if (reviewQuizCandidates != null)
        reviewQuizCandidates.publishApprovedByProduct(productId);
      picked.addAll(pickLeastAsked(quizMapper.getReviewQuizListByProduct(productId), askedCounts, 1));
    }
    return picked;
  }

  /** How many times each question about the animal was asked in the user's earlier orders. */
  private Map<Integer, Integer> getAskedCounts(String username, String productId) {
    Map<Integer, Integer> counts = new HashMap<>();
    if (username != null) {
      for (Integer quizId : quizResultMapper.getAnsweredQuizIdList(username, productId)) {
        counts.merge(quizId, 1, Integer::sum);
      }
    }
    return counts;
  }

  /**
   * Picks {@code count} questions at random, never-asked ones first, then the ones asked the fewest times.
   */
  static List<Quiz> pickLeastAsked(List<Quiz> quizList, Map<Integer, Integer> askedCounts, int count) {
    List<Quiz> shuffled = new ArrayList<>(quizList);
    Collections.shuffle(shuffled);
    // a stable sort keeps the random order among questions asked the same number of times
    shuffled.sort(Comparator.comparingInt(quiz -> askedCounts.getOrDefault(quiz.getQuizId(), 0)));
    return new ArrayList<>(shuffled.subList(0, Math.min(count, shuffled.size())));
  }

  /**
   * Saves how the buyer answered each question, once the order has been placed.
   *
   * @param results
   *          the results (all with the new order id)
   */
  @Transactional
  public void saveQuizResults(List<QuizResult> results) {
    for (QuizResult result : results) {
      quizResultMapper.insertQuizResult(result);
    }
  }

  public List<PurchasedAnimal> getPurchasedAnimalList(String username) {
    return quizResultMapper.getPurchasedAnimalList(username);
  }

  /**
   * Quiz results of one animal in one order. Empty if the order is not the user's or has no quiz result.
   */
  public List<QuizResult> getQuizResultList(String username, int orderId, String productId) {
    return quizResultMapper.getQuizResultList(username, orderId, productId);
  }

  public void validateForCheckout(java.util.Set<String> products, List<QuizResult> results) {
    if (products.isEmpty() || results.isEmpty())
      throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.CONFLICT,
          "구매 전 퀴즈를 다시 풀어 주세요.");
    java.util.Set<Integer> seen = new java.util.HashSet<>();
    if (!products.equals(results.stream().map(QuizResult::getProductId).collect(java.util.stream.Collectors.toSet())))
      throw invalidQuiz();
    for (String product : products) {
      java.util.Set<Integer> base = quizMapper.getQuizListByProduct(product).stream().map(Quiz::getQuizId)
          .collect(java.util.stream.Collectors.toSet());
      int basic = 0, ai = 0;
      for (QuizResult result : results)
        if (product.equals(result.getProductId())) {
          if (!seen.add(result.getQuizId()))
            throw invalidQuiz();
          if (reviewQuizCandidates != null)
            reviewQuizCandidates.lockForCheckout(result.getQuizId());
          Quiz current = quizMapper.lockQuiz(result.getQuizId());
          if (current == null || !product.equals(current.getProductId())
              || !java.util.Objects.equals(current.getQuestion(), result.getQuestion())
              || !current.getChoices().equals(result.getChoices()) || current.getAnswer() != result.getAnswer()
              || !java.util.Objects.equals(current.getExplanation(), result.getExplanation()))
            throw invalidQuiz();
          if (base.contains(result.getQuizId()))
            basic++;
          else if (quizMapper.getReviewQuizListByProduct(product).stream()
              .anyMatch(q -> q.getQuizId() == result.getQuizId()))
            ai++;
          else
            throw invalidQuiz();
        }
      if (basic != QUESTIONS_PER_ANIMAL || ai > 1)
        throw invalidQuiz();
    }
  }

  private org.springframework.web.server.ResponseStatusException invalidQuiz() {
    return new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.CONFLICT,
        "상품 또는 퀴즈 검수 결과가 변경되었습니다. 구매 전 퀴즈를 다시 풀어 주세요.");
  }

}
