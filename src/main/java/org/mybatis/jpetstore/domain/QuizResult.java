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
package org.mybatis.jpetstore.domain;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;

/**
 * How a buyer answered one pre-purchase quiz question, saved with the order.
 */
public class QuizResult implements Serializable {

  private static final long serialVersionUID = 3402779166145962104L;

  private int orderId;
  private int quizId;
  private String productId;
  /** Choices crossed out before the right answer, comma separated (e.g. "1,3"). Empty = right first time. */
  private String wrongChoices = "";
  private int wrongCount;

  // question details, filled when reading results back
  private String productName;
  private String question;
  private String choice1;
  private String choice2;
  private String choice3;
  private String choice4;
  private int answer;
  private String explanation;

  public QuizResult() {
  }

  /**
   * Creates the result of one solved question.
   *
   * @param orderId
   *          the order the quiz was taken for
   * @param quiz
   *          the question
   * @param wrongChoices
   *          the choices crossed out before the right answer, in the order they were picked
   */
  public QuizResult(int orderId, Quiz quiz, Collection<Integer> wrongChoices) {
    this.orderId = orderId;
    this.quizId = quiz.getQuizId();
    this.productId = quiz.getProductId();
    this.productName = quiz.getProductName();
    this.question = quiz.getQuestion();
    this.choice1 = quiz.getChoice1();
    this.choice2 = quiz.getChoice2();
    this.choice3 = quiz.getChoice3();
    this.choice4 = quiz.getChoice4();
    this.answer = quiz.getAnswer();
    this.explanation = quiz.getExplanation();
    this.wrongChoices = wrongChoices.stream().map(String::valueOf).collect(Collectors.joining(","));
    this.wrongCount = wrongChoices.size();
  }

  public boolean isFirstTry() {
    return wrongCount == 0;
  }

  public List<String> getChoices() {
    return Arrays.asList(choice1, choice2, choice3, choice4);
  }

  /**
   * The four choices with what the buyer did with each one.
   *
   * @return the choice results
   */
  public List<ChoiceResult> getChoiceResults() {
    List<Integer> wrong = new ArrayList<>();
    if (wrongChoices != null && !wrongChoices.isEmpty()) {
      for (String choice : wrongChoices.split(",")) {
        wrong.add(Integer.valueOf(choice.trim()));
      }
    }
    List<String> choices = getChoices();
    List<ChoiceResult> results = new ArrayList<>();
    for (int i = 0; i < choices.size(); i++) {
      int number = i + 1;
      String status = number == answer ? "CORRECT" : wrong.contains(number) ? "WRONG" : "NONE";
      results.add(new ChoiceResult(number, choices.get(i), status));
    }
    return results;
  }

  public int getOrderId() {
    return orderId;
  }

  public void setOrderId(int orderId) {
    this.orderId = orderId;
  }

  public int getQuizId() {
    return quizId;
  }

  public void setQuizId(int quizId) {
    this.quizId = quizId;
  }

  public String getProductId() {
    return productId;
  }

  public void setProductId(String productId) {
    this.productId = productId;
  }

  public String getWrongChoices() {
    return wrongChoices;
  }

  public void setWrongChoices(String wrongChoices) {
    this.wrongChoices = wrongChoices;
  }

  public int getWrongCount() {
    return wrongCount;
  }

  public void setWrongCount(int wrongCount) {
    this.wrongCount = wrongCount;
  }

  public String getProductName() {
    return productName;
  }

  public void setProductName(String productName) {
    this.productName = productName;
  }

  public String getQuestion() {
    return question;
  }

  public void setQuestion(String question) {
    this.question = question;
  }

  public String getChoice1() {
    return choice1;
  }

  public void setChoice1(String choice1) {
    this.choice1 = choice1;
  }

  public String getChoice2() {
    return choice2;
  }

  public void setChoice2(String choice2) {
    this.choice2 = choice2;
  }

  public String getChoice3() {
    return choice3;
  }

  public void setChoice3(String choice3) {
    this.choice3 = choice3;
  }

  public String getChoice4() {
    return choice4;
  }

  public void setChoice4(String choice4) {
    this.choice4 = choice4;
  }

  public int getAnswer() {
    return answer;
  }

  public void setAnswer(int answer) {
    this.answer = answer;
  }

  public String getExplanation() {
    return explanation;
  }

  public void setExplanation(String explanation) {
    this.explanation = explanation;
  }

  /**
   * One choice of a saved question: CORRECT (the answer), WRONG (picked before the answer) or NONE.
   */
  public static class ChoiceResult implements Serializable {

    private static final long serialVersionUID = -2290518472351726640L;

    private final int number;
    private final String text;
    private final String status;

    public ChoiceResult(int number, String text, String status) {
      this.number = number;
      this.text = text;
      this.status = status;
    }

    public int getNumber() {
      return number;
    }

    public String getText() {
      return text;
    }

    public String getStatus() {
      return status;
    }
  }

}
