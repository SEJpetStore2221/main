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
package org.mybatis.jpetstore.web.controllers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mybatis.jpetstore.domain.Account;
import org.mybatis.jpetstore.domain.Cart;
import org.mybatis.jpetstore.domain.Item;
import org.mybatis.jpetstore.domain.Product;
import org.mybatis.jpetstore.domain.Quiz;
import org.mybatis.jpetstore.domain.QuizResult;
import org.mybatis.jpetstore.domain.QuizResult.ChoiceResult;
import org.mybatis.jpetstore.service.QuizService;
import org.mybatis.jpetstore.web.controllers.QuizController.ChoiceState;
import org.mybatis.jpetstore.web.controllers.QuizController.QuizQuestion;
import org.mybatis.jpetstore.web.controllers.QuizController.QuizSession;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.ui.Model;

@ExtendWith(MockitoExtension.class)
class QuizControllerTest {

  @Mock
  private QuizService quizService;

  @InjectMocks
  private QuizController quizController;

  private MockHttpSession session;

  @BeforeEach
  void setUp() {
    session = new MockHttpSession();
    // the quiz is for signed-in buyers (checkout needs one anyway)
    signOn("j2ee");
  }

  @Test
  void viewQuizWithEmptyCartRedirectsToCart() {
    session.setAttribute("cart", new Cart());

    String view = quizController.viewQuiz(session, new ExtendedModelMap());

    assertThat(view).isEqualTo("redirect:/cart");
  }

  @Test
  void viewQuizCreatesQuizForAnimalsInCart() {
    session.setAttribute("cart", cartWith("FI-FW-02"));
    when(quizService.createQuiz(eq(List.of("FI-FW-02")), any())).thenReturn(quizList("FI-FW-02", 3));
    Model model = new ExtendedModelMap();

    String view = quizController.viewQuiz(session, model);

    assertThat(view).isEqualTo("quiz/Quiz");
    QuizSession quizSession = (QuizSession) model.asMap().get(QuizController.QUIZ_SESSION);
    assertThat(quizSession.getQuestions()).hasSize(3);
    assertThat(quizSession.isPassed()).isFalse();
    assertThat(QuizController.isPassed(session)).isFalse();
  }

  @Test
  void viewQuizKeepsQuizWhileCartAnimalsAreTheSame() {
    session.setAttribute("cart", cartWith("FI-FW-02"));
    when(quizService.createQuiz(anyCollection(), any())).thenReturn(quizList("FI-FW-02", 3));

    quizController.viewQuiz(session, new ExtendedModelMap());
    quizController.viewQuiz(session, new ExtendedModelMap());

    verify(quizService, times(1)).createQuiz(anyCollection(), any());
  }

  @Test
  void viewQuizCreatesNewQuizWhenCartAnimalsChange() {
    Cart cart = cartWith("FI-FW-02");
    session.setAttribute("cart", cart);
    when(quizService.createQuiz(anyCollection(), any())).thenReturn(quizList("FI-FW-02", 3));
    quizController.viewQuiz(session, new ExtendedModelMap());

    cart.addItem(item("K9-BD-01"), true);
    quizController.viewQuiz(session, new ExtendedModelMap());

    verify(quizService, times(2)).createQuiz(anyCollection(), any());
  }

  @Test
  void wrongChoiceIsCrossedOutAndAnswerIsHiddenUntilSolved() {
    session.setAttribute("cart", cartWith("FI-FW-02"));
    when(quizService.createQuiz(anyCollection(), any())).thenReturn(quizList("FI-FW-02", 1));
    quizController.viewQuiz(session, new ExtendedModelMap());

    // answer is 2 (see quizList)
    String view = quizController.answer(0, 1, session);

    assertThat(view).isEqualTo("redirect:/quiz#animal1");
    QuizQuestion question = quizSession().getQuestions().get(0);
    assertThat(question.isSolved()).isFalse();
    assertThat(question.getWrongCount()).isEqualTo(1);
    assertThat(question.getExplanation()).isNull();
    assertThat(question.getChoiceStates()).extracting(ChoiceState::getStatus).containsExactly(ChoiceState.WRONG,
        ChoiceState.OPEN, ChoiceState.OPEN, ChoiceState.OPEN);
  }

  @Test
  void crossedOutChoiceCannotBeChosenAgain() {
    session.setAttribute("cart", cartWith("FI-FW-02"));
    when(quizService.createQuiz(anyCollection(), any())).thenReturn(quizList("FI-FW-02", 1));
    quizController.viewQuiz(session, new ExtendedModelMap());

    quizController.answer(0, 1, session);
    quizController.answer(0, 1, session);

    assertThat(quizSession().getQuestions().get(0).getWrongCount()).isEqualTo(1);
  }

  @Test
  void correctChoiceSolvesQuestionAndShowsExplanation() {
    session.setAttribute("cart", cartWith("FI-FW-02"));
    when(quizService.createQuiz(anyCollection(), any())).thenReturn(quizList("FI-FW-02", 1));
    quizController.viewQuiz(session, new ExtendedModelMap());

    quizController.answer(0, 3, session);
    quizController.answer(0, 2, session);

    QuizQuestion question = quizSession().getQuestions().get(0);
    assertThat(question.isSolved()).isTrue();
    assertThat(question.getWrongCount()).isEqualTo(1);
    assertThat(question.getExplanation()).isEqualTo("explanation 1");
    assertThat(question.getChoiceStates()).extracting(ChoiceState::getStatus).containsExactly(ChoiceState.CLOSED,
        ChoiceState.CORRECT, ChoiceState.WRONG, ChoiceState.CLOSED);
  }

  @Test
  void quizIsPassedOnlyWhenEveryQuestionIsSolved() {
    session.setAttribute("cart", cartWith("FI-FW-02"));
    when(quizService.createQuiz(anyCollection(), any())).thenReturn(quizList("FI-FW-02", 3));
    quizController.viewQuiz(session, new ExtendedModelMap());

    quizController.answer(0, 2, session);
    quizController.answer(1, 2, session);
    assertThat(QuizController.isPassed(session)).isFalse();

    quizController.answer(2, 2, session);
    assertThat(QuizController.isPassed(session)).isTrue();
  }

  @Test
  void firstTryCountOnlyCountsQuestionsSolvedWithoutWrongChoice() {
    session.setAttribute("cart", cartWith("FI-FW-02"));
    when(quizService.createQuiz(anyCollection(), any())).thenReturn(quizList("FI-FW-02", 3));
    quizController.viewQuiz(session, new ExtendedModelMap());

    quizController.answer(0, 2, session); // right first time
    quizController.answer(1, 1, session); // wrong, then right
    quizController.answer(1, 2, session);
    assertThat(quizSession().getFirstTryCount()).isEqualTo(1);

    quizController.answer(2, 2, session); // right first time
    assertThat(quizSession().getFirstTryCount()).isEqualTo(2);
    assertThat(quizSession().getSolvedCount()).isEqualTo(3);
  }

  @Test
  void passedQuizNoLongerCountsWhenCartAnimalsChange() {
    Cart cart = cartWith("FI-FW-02");
    session.setAttribute("cart", cart);
    when(quizService.createQuiz(anyCollection(), any())).thenReturn(quizList("FI-FW-02", 1));
    quizController.viewQuiz(session, new ExtendedModelMap());
    quizController.answer(0, 2, session);
    assertThat(QuizController.isPassed(session)).isTrue();

    cart.addItem(item("K9-BD-01"), true);

    assertThat(QuizController.isPassed(session)).isFalse();
  }

  @Test
  void answerWithoutQuizRedirectsToQuiz() {
    session.setAttribute("cart", cartWith("FI-FW-02"));

    String view = quizController.answer(0, 1, session);

    assertThat(view).isEqualTo("redirect:/quiz");
  }

  @Test
  void correctAnswerKeepsCardOnQuestionUntilNextIsPressed() {
    session.setAttribute("cart", cartWith("FI-FW-02"));
    when(quizService.createQuiz(anyCollection(), any())).thenReturn(quizList("FI-FW-02", 3));
    quizController.viewQuiz(session, new ExtendedModelMap());

    String view = quizController.answer(0, 2, session);

    assertThat(view).isEqualTo("redirect:/quiz#animal1");
    QuizSession.AnimalQuiz animal = quizSession().getAnimals().get(0);
    assertThat(animal.getCurrentIndex()).isEqualTo(0);
    assertThat(animal.getCurrent().isSolved()).isTrue();
    assertThat(animal.getNextIndex()).isEqualTo(1);

    assertThat(quizController.move(1, session)).isEqualTo("redirect:/quiz#animal1");
    animal = quizSession().getAnimals().get(0);
    assertThat(animal.getCurrentIndex()).isEqualTo(1);
    assertThat(animal.getQuestionNumber()).isEqualTo(2);
    assertThat(animal.getPreviousIndex()).isEqualTo(0);
    assertThat(animal.getNextIndex()).isEqualTo(-1);
  }

  @Test
  void wrongAnswerKeepsCardOnSameQuestion() {
    session.setAttribute("cart", cartWith("FI-FW-02"));
    when(quizService.createQuiz(anyCollection(), any())).thenReturn(quizList("FI-FW-02", 3));
    quizController.viewQuiz(session, new ExtendedModelMap());

    quizController.answer(0, 1, session);

    assertThat(quizSession().getAnimals().get(0).getCurrentIndex()).isEqualTo(0);
  }

  @Test
  void cardCanGoBackToSolvedQuestionAndForwardAgain() {
    session.setAttribute("cart", cartWith("FI-FW-02"));
    when(quizService.createQuiz(anyCollection(), any())).thenReturn(quizList("FI-FW-02", 3));
    quizController.viewQuiz(session, new ExtendedModelMap());
    quizController.answer(0, 2, session);
    quizController.move(1, session);

    assertThat(quizController.move(0, session)).isEqualTo("redirect:/quiz#animal1");
    QuizSession.AnimalQuiz animal = quizSession().getAnimals().get(0);
    assertThat(animal.getCurrentIndex()).isEqualTo(0);
    assertThat(animal.getCurrent().isSolved()).isTrue();
    assertThat(animal.getPreviousIndex()).isEqualTo(-1);
    assertThat(animal.getNextIndex()).isEqualTo(1);

    // answering a solved question again does not move the card
    assertThat(quizController.answer(0, 2, session)).isEqualTo("redirect:/quiz#animal1");
    assertThat(quizSession().getAnimals().get(0).getCurrentIndex()).isEqualTo(0);

    quizController.move(1, session);
    assertThat(quizSession().getAnimals().get(0).getCurrentIndex()).isEqualTo(1);
  }

  @Test
  void cardCannotSkipAheadOfUnsolvedQuestion() {
    session.setAttribute("cart", cartWith("FI-FW-02"));
    when(quizService.createQuiz(anyCollection(), any())).thenReturn(quizList("FI-FW-02", 3));
    quizController.viewQuiz(session, new ExtendedModelMap());

    quizController.move(2, session);
    quizController.move(1, session);

    assertThat(quizSession().getAnimals().get(0).getCurrentIndex()).isEqualTo(0);
    assertThat(quizController.move(5, session)).isEqualTo("redirect:/quiz");
  }

  @Test
  void eachAnimalHasItsOwnCard() {
    Cart cart = cartWith("FI-FW-02");
    cart.addItem(item("K9-BD-01"), true);
    session.setAttribute("cart", cart);
    List<Quiz> quizList = new ArrayList<>(quizList("FI-FW-02", 3));
    quizList.addAll(quizList("K9-BD-01", 3));
    when(quizService.createQuiz(anyCollection(), any())).thenReturn(quizList);
    quizController.viewQuiz(session, new ExtendedModelMap());

    String view = quizController.answer(3, 2, session);

    assertThat(view).isEqualTo("redirect:/quiz#animal2");
    List<QuizSession.AnimalQuiz> animals = quizSession().getAnimals();
    assertThat(animals).hasSize(2);
    assertThat(animals.get(0).getProductId()).isEqualTo("FI-FW-02");
    assertThat(animals.get(0).getCurrentIndex()).isEqualTo(0);
    assertThat(animals.get(1).getProductId()).isEqualTo("K9-BD-01");
    assertThat(animals.get(1).getCurrentIndex()).isEqualTo(3);
    assertThat(animals.get(1).getNextIndex()).isEqualTo(4);
    assertThat(animals.get(1).getSolvedCount()).isEqualTo(1);
  }

  @Test
  void signedInUserGetsQuestionsPickedFromTheirOwnHistory() {
    signOn("j2ee");
    session.setAttribute("cart", cartWith("FI-FW-02"));
    when(quizService.createQuiz(anyCollection(), eq("j2ee"))).thenReturn(quizList("FI-FW-02", 3));

    quizController.viewQuiz(session, new ExtendedModelMap());

    verify(quizService).createQuiz(List.of("FI-FW-02"), "j2ee");
    assertThat(quizSession().getUsername()).isEqualTo("j2ee");
  }

  @Test
  void visitorIsSentToSignInBeforeTheQuizAndBroughtBackAfter() {
    session.removeAttribute("accountBean");
    session.setAttribute("cart", cartWith("FI-FW-02"));

    String view = quizController.viewQuiz(session, new ExtendedModelMap());

    // no quiz is made for a visitor, so it is not answered twice (before and after signing in)
    assertThat(view).isEqualTo("redirect:/account");
    assertThat(session.getAttribute(AccountController.AFTER_SIGNON)).isEqualTo("/quiz");
    assertThat(quizSession()).isNull();
    verifyNoInteractions(quizService);
  }

  @Test
  void switchingUsersPicksQuestionsForTheNewUser() {
    session.setAttribute("cart", cartWith("FI-FW-02"));
    when(quizService.createQuiz(anyCollection(), any())).thenReturn(quizList("FI-FW-02", 3));
    quizController.viewQuiz(session, new ExtendedModelMap());

    signOn("ACID");
    quizController.viewQuiz(session, new ExtendedModelMap());

    verify(quizService).createQuiz(List.of("FI-FW-02"), "j2ee");
    verify(quizService).createQuiz(List.of("FI-FW-02"), "ACID");
    assertThat(quizSession().getUsername()).isEqualTo("ACID");
  }

  private QuizSession quizSession() {
    return (QuizSession) session.getAttribute(QuizController.QUIZ_SESSION);
  }

  private static Cart cartWith(String productId) {
    Cart cart = new Cart();
    cart.addItem(item(productId), true);
    return cart;
  }

  private static Item item(String productId) {
    Product product = new Product();
    product.setProductId(productId);
    Item item = new Item();
    item.setItemId("ITEM-" + productId);
    item.setProduct(product);
    return item;
  }

  /** Builds quiz questions whose answer is always choice 2. */
  private static List<Quiz> quizList(String productId, int count) {
    List<Quiz> quizList = new ArrayList<>();
    for (int i = 1; i <= count; i++) {
      Quiz quiz = new Quiz();
      quiz.setQuizId(i);
      quiz.setProductId(productId);
      quiz.setProductName("Goldfish");
      quiz.setQuestion("question " + i);
      quiz.setChoice1("a");
      quiz.setChoice2("b");
      quiz.setChoice3("c");
      quiz.setChoice4("d");
      quiz.setAnswer(2);
      quiz.setExplanation("explanation " + i);
      quizList.add(quiz);
    }
    return quizList;
  }

  @Test
  void quizResultsToSaveKeepWrongChoicesInOrder() {
    session.setAttribute("cart", cartWith("FI-FW-02"));
    when(quizService.createQuiz(anyCollection(), any())).thenReturn(quizList("FI-FW-02", 2));
    quizController.viewQuiz(session, new ExtendedModelMap());
    quizController.answer(0, 4, session);
    quizController.answer(0, 1, session);
    quizController.answer(0, 2, session);
    quizController.answer(1, 2, session);

    List<QuizResult> results = quizSession().toQuizResults(1000);

    assertThat(results).extracting(QuizResult::getQuizId).containsExactly(1, 2);
    assertThat(results).extracting(QuizResult::getWrongChoices).containsExactly("4,1", "");
    assertThat(results).extracting(QuizResult::getWrongCount).containsExactly(2, 0);
    assertThat(results).allMatch(result -> result.getOrderId() == 1000);
  }

  @Test
  void quizResultWithoutSignOnRedirectsToAccount() {
    session.removeAttribute("accountBean");
    Model model = new ExtendedModelMap();

    assertThat(quizController.viewQuizResult(1000, "FI-FW-02", session, model)).isEqualTo("redirect:/account");
  }

  @Test
  void quizResultOfOwnOrderIsShown() {
    signOn("j2ee");
    QuizResult firstTry = savedResult(1, "");
    QuizResult retried = savedResult(2, "1,3");
    when(quizService.getQuizResultList("j2ee", 1000, "FI-FW-02")).thenReturn(List.of(firstTry, retried));
    Model model = new ExtendedModelMap();

    String view = quizController.viewQuizResult(1000, "FI-FW-02", session, model);

    assertThat(view).isEqualTo("quiz/QuizResult");
    assertThat(model.asMap()).containsEntry("productName", "Goldfish").containsEntry("firstTryCount", 1)
        .containsEntry("orderId", 1000);
    assertThat(retried.getChoiceResults()).extracting(ChoiceResult::getStatus).containsExactly("WRONG", "CORRECT",
        "WRONG", "NONE");
  }

  @Test
  void quizResultNotFoundShowsError() {
    signOn("j2ee");
    when(quizService.getQuizResultList("j2ee", 1000, "FI-FW-02")).thenReturn(List.of());
    Model model = new ExtendedModelMap();

    assertThat(quizController.viewQuizResult(1000, "FI-FW-02", session, model)).isEqualTo("common/Error");
    assertThat(model.asMap()).containsKey("message");
  }

  private void signOn(String username) {
    Account account = new Account();
    account.setUsername(username);
    session.setAttribute("accountBean", new AccountController.AccountSession(account, List.of(), true));
  }

  private static QuizResult savedResult(int quizId, String wrongChoices) {
    QuizResult result = new QuizResult();
    result.setOrderId(1000);
    result.setQuizId(quizId);
    result.setProductId("FI-FW-02");
    result.setProductName("Goldfish");
    result.setWrongChoices(wrongChoices);
    result.setWrongCount(wrongChoices.isEmpty() ? 0 : wrongChoices.split(",").length);
    result.setChoice1("a");
    result.setChoice2("b");
    result.setChoice3("c");
    result.setChoice4("d");
    result.setAnswer(2);
    return result;
  }

}
