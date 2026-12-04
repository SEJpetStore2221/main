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

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mybatis.jpetstore.domain.PurchasedAnimal;
import org.mybatis.jpetstore.domain.Quiz;
import org.mybatis.jpetstore.domain.QuizResult;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.transaction.annotation.Transactional;

@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = MapperTestContext.class)
@Transactional
class QuizResultMapperTest {

  @Autowired
  private QuizResultMapper mapper;

  @Autowired
  private JdbcTemplate jdbcTemplate;

  @BeforeEach
  void setUp() {
    // order 9001: one bulldog (EST-6) and two iguanas (EST-13) bought by j2ee
    insertOrder(9001, "j2ee");
    insertLineItem(9001, 1, "EST-6", 1);
    insertLineItem(9001, 2, "EST-13", 2);
  }

  @Test
  void insertAndReadBackQuizResults() {
    // bulldog quiz 41 (answer 2): choices 1 and 3 crossed out first; quiz 45 right first time
    mapper.insertQuizResult(new QuizResult(9001, quiz(41, "K9-BD-01"), List.of(1, 3)));
    mapper.insertQuizResult(new QuizResult(9001, quiz(45, "K9-BD-01"), List.of()));

    List<QuizResult> results = mapper.getQuizResultList("j2ee", 9001, "K9-BD-01");

    assertThat(results).hasSize(2);
    QuizResult first = results.get(0);
    assertThat(first.getQuizId()).isEqualTo(41);
    assertThat(first.getProductName()).isEqualTo("Bulldog");
    assertThat(first.getQuestion()).isEqualTo("불독이 더위에 특히 약한 이유는?");
    assertThat(first.getWrongCount()).isEqualTo(2);
    assertThat(first.getChoiceResults()).extracting(QuizResult.ChoiceResult::getStatus).containsExactly("WRONG",
        "CORRECT", "WRONG", "NONE");
    assertThat(results.get(1).isFirstTry()).isTrue();
  }

  @Test
  void quizResultsOfAnotherUsersOrderAreNotReturned() {
    mapper.insertQuizResult(new QuizResult(9001, quiz(41, "K9-BD-01"), List.of()));

    assertThat(mapper.getQuizResultList("ACID", 9001, "K9-BD-01")).isEmpty();
  }

  @Test
  void purchasedAnimalsSummariseQuizPerOrderAndAnimal() {
    mapper.insertQuizResult(new QuizResult(9001, quiz(111, "RP-LI-02"), List.of()));
    mapper.insertQuizResult(new QuizResult(9001, quiz(112, "RP-LI-02"), List.of(2)));
    mapper.insertQuizResult(new QuizResult(9001, quiz(113, "RP-LI-02"), List.of()));

    List<PurchasedAnimal> animals = mapper.getPurchasedAnimalList("j2ee");

    assertThat(animals).extracting(PurchasedAnimal::getProductName).containsExactly("Bulldog", "Iguana");
    PurchasedAnimal bulldog = animals.get(0);
    assertThat(bulldog.getOrderId()).isEqualTo(9001);
    assertThat(bulldog.getQuantity()).isEqualTo(1);
    assertThat(bulldog.isQuizTaken()).isFalse();
    PurchasedAnimal iguana = animals.get(1);
    assertThat(iguana.getQuantity()).isEqualTo(2);
    assertThat(iguana.getQuizCount()).isEqualTo(3);
    assertThat(iguana.getFirstTryCount()).isEqualTo(2);
    assertThat(mapper.getPurchasedAnimalList("ACID")).isEmpty();
  }

  @Test
  void answeredQuestionsAreListedOncePerOrderForThatUserAndAnimal() {
    // j2ee bought bulldogs twice and was asked question 41 both times
    insertOrder(9002, "j2ee");
    insertLineItem(9002, 1, "EST-6", 1);
    mapper.insertQuizResult(new QuizResult(9001, quiz(41, "K9-BD-01"), List.of()));
    mapper.insertQuizResult(new QuizResult(9001, quiz(45, "K9-BD-01"), List.of()));
    mapper.insertQuizResult(new QuizResult(9002, quiz(41, "K9-BD-01"), List.of(1)));
    mapper.insertQuizResult(new QuizResult(9001, quiz(111, "RP-LI-02"), List.of()));

    assertThat(mapper.getAnsweredQuizIdList("j2ee", "K9-BD-01")).containsExactlyInAnyOrder(41, 45, 41);
    assertThat(mapper.getAnsweredQuizIdList("ACID", "K9-BD-01")).isEmpty();
  }

  private static Quiz quiz(int quizId, String productId) {
    Quiz quiz = new Quiz();
    quiz.setQuizId(quizId);
    quiz.setProductId(productId);
    return quiz;
  }

  private void insertOrder(int orderId, String username) {
    jdbcTemplate.update("INSERT INTO orders (orderid, userid, orderdate, shipaddr1, shipcity, shipstate, shipzip,"
        + " shipcountry, billaddr1, billcity, billstate, billzip, billcountry, courier, totalprice, billtofirstname,"
        + " billtolastname, shiptofirstname, shiptolastname, creditcard, exprdate, cardtype, locale)"
        + " VALUES (?, ?, now(), 'a', 'c', 's', 'z', 'KR', 'a', 'c', 's', 'z', 'KR', 'UPS', 55.50, 'f', 'l', 'f', 'l',"
        + " '999 9999 9999 9999', '12/03', 'Visa', 'CA')", orderId, username);
  }

  private void insertLineItem(int orderId, int lineNum, String itemId, int quantity) {
    jdbcTemplate.update(
        "INSERT INTO lineitem (orderid, linenum, itemid, quantity, unitprice) VALUES (?, ?, ?, ?, 18.50)", orderId,
        lineNum, itemId, quantity);
  }

}
