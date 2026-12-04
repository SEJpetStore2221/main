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
package org.mybatis.jpetstore.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;
import org.mybatis.jpetstore.domain.PurchasedAnimal;
import org.mybatis.jpetstore.domain.QuizResult;

/**
 * The Interface QuizResultMapper.
 */
public interface QuizResultMapper {

  void insertQuizResult(QuizResult quizResult);

  /**
   * Quiz results of one animal in one order, only if the order belongs to the user.
   */
  List<QuizResult> getQuizResultList(@Param("username") String username, @Param("orderId") int orderId,
      @Param("productId") String productId);

  /**
   * Animals the user has bought, one row per order and animal, newest order first.
   */
  List<PurchasedAnimal> getPurchasedAnimalList(String username);

  /**
   * Ids of the questions about one animal the user answered in earlier orders, once per order (repeats show how often a
   * question was asked).
   */
  List<Integer> getAnsweredQuizIdList(@Param("username") String username, @Param("productId") String productId);

}
