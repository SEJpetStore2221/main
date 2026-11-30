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
import java.util.List;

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

  public QuizService(QuizMapper quizMapper, QuizResultMapper quizResultMapper) {
    this.quizMapper = quizMapper;
    this.quizResultMapper = quizResultMapper;
  }

  public List<Quiz> getQuizListByProduct(String productId) {
    return quizMapper.getQuizListByProduct(productId);
  }

  /**
   * Picks {@link #QUESTIONS_PER_ANIMAL} random questions for each product in the cart, grouped by product in the given
   * order. A product with fewer questions gives all it has; a product without questions is skipped.
   *
   * @param productIds
   *          the product ids in the cart
   *
   * @return the questions (empty if none of the products has a quiz)
   */
  public List<Quiz> createQuiz(Collection<String> productIds) {
    List<Quiz> picked = new ArrayList<>();
    for (String productId : productIds) {
      List<Quiz> quizList = new ArrayList<>(quizMapper.getQuizListByProduct(productId));
      Collections.shuffle(quizList);
      picked.addAll(quizList.subList(0, Math.min(QUESTIONS_PER_ANIMAL, quizList.size())));
    }
    return picked;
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

}
