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

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

import javax.servlet.http.HttpSession;

import org.mybatis.jpetstore.domain.Cart;
import org.mybatis.jpetstore.domain.CartItem;
import org.mybatis.jpetstore.domain.Quiz;
import org.mybatis.jpetstore.domain.QuizResult;
import org.mybatis.jpetstore.service.QuizService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Pre-purchase quiz shown between the cart and checkout. A wrong choice is crossed out and cannot be picked again; the
 * buyer keeps choosing until the answer is found. Checkout opens only after every question is answered.
 * <p>
 * The answers stay in the session on the server; the page only receives the state of each choice.
 */
@Controller
@RequestMapping("/quiz")
public class QuizController {

  /** Session attribute holding the quiz in progress. */
  public static final String QUIZ_SESSION = "quizSession";

  private static final String QUIZ_VIEW = "quiz/Quiz";
  private static final String QUIZ_RESULT_VIEW = "quiz/QuizResult";
  private static final String ERROR_VIEW = "common/Error";

  @Autowired
  private QuizService quizService;

  /**
   * Shows the quiz for the animals in the cart, creating it on first visit or when the animals in the cart changed.
   *
   * @param session
   *          the session
   * @param model
   *          the model
   *
   * @return the string
   */
  @GetMapping({ "", "/" })
  public String viewQuiz(HttpSession session, Model model) {
    Cart cart = (Cart) session.getAttribute("cart");
    if (cart == null || cart.getNumberOfItems() == 0) {
      return "redirect:/cart";
    }
    // checkout needs a signed-in user, and questions are picked from that user's history: sign in first, then come
    // back here, so the quiz is not answered twice
    if (getSignedInUsername(session) == null) {
      session.setAttribute(AccountController.AFTER_SIGNON, AccountController.AFTER_SIGNON_QUIZ);
      return "redirect:/account";
    }
    QuizSession quizSession = getCurrentQuizSession(session, cart);
    if (quizSession == null) {
      List<String> productIds = getProductIds(cart);
      String username = getSignedInUsername(session);
      try {
        // a returning buyer gets questions not asked in earlier orders of the same animal first
        quizSession = new QuizSession(productIds, username, quizService.createQuiz(productIds, username));
      } catch (org.springframework.web.server.ResponseStatusException ex) {
        model.addAttribute("message", ex.getReason());
        return ERROR_VIEW;
      }
      session.setAttribute(QUIZ_SESSION, quizSession);
    }
    model.addAttribute(QUIZ_SESSION, quizSession);
    return QUIZ_VIEW;
  }

  /**
   * Checks one choice of one question.
   *
   * @param index
   *          the question index (0-based)
   * @param choice
   *          the selected choice (1~4)
   * @param session
   *          the session
   *
   * @return the string
   */
  @PostMapping("/answer")
  public String answer(@RequestParam("index") int index, @RequestParam("choice") int choice, HttpSession session) {
    Cart cart = (Cart) session.getAttribute("cart");
    QuizSession quizSession = cart == null ? null : getCurrentQuizSession(session, cart);
    if (quizSession == null || index < 0 || index >= quizSession.getQuestions().size()) {
      return "redirect:/quiz";
    }
    // a right answer keeps the card on this question with its explanation; "다음 문제" moves on
    quizSession.getQuestions().get(index).choose(choice);
    return "redirect:/quiz#animal" + quizSession.getAnimalNumber(index);
  }

  /**
   * Shows another question in the card of an animal: a solved one, or the next one once the current one is solved.
   *
   * @param index
   *          the question index (0-based)
   * @param session
   *          the session
   *
   * @return the string
   */
  @PostMapping("/move")
  public String move(@RequestParam("index") int index, HttpSession session) {
    Cart cart = (Cart) session.getAttribute("cart");
    QuizSession quizSession = cart == null ? null : getCurrentQuizSession(session, cart);
    if (quizSession == null || index < 0 || index >= quizSession.getQuestions().size()) {
      return "redirect:/quiz";
    }
    quizSession.moveTo(index, quizSession.getQuestions().get(index).getProductId());
    return "redirect:/quiz#animal" + quizSession.getAnimalNumber(index);
  }

  /**
   * Shows how the signed-in user answered the quiz for one animal of one of their orders.
   *
   * @param orderId
   *          the order id
   * @param productId
   *          the animal (product) id
   * @param session
   *          the session
   * @param model
   *          the model
   *
   * @return the string
   */
  @GetMapping("/result")
  public String viewQuizResult(@RequestParam("orderId") int orderId, @RequestParam("productId") String productId,
      HttpSession session, Model model) {
    AccountController.AccountSession accountSession = (AccountController.AccountSession) session
        .getAttribute("accountBean");
    if (accountSession == null || !accountSession.isAuthenticated()) {
      return "redirect:/account";
    }
    List<QuizResult> results = quizService.getQuizResultList(accountSession.getAccount().getUsername(), orderId,
        productId);
    if (results.isEmpty()) {
      model.addAttribute("message", "퀴즈 결과를 찾을 수 없습니다.");
      return ERROR_VIEW;
    }
    int firstTryCount = 0;
    for (QuizResult result : results) {
      if (result.isFirstTry()) {
        firstTryCount++;
      }
    }
    model.addAttribute("quizResults", results);
    model.addAttribute("orderId", orderId);
    model.addAttribute("productName", results.get(0).getProductName());
    model.addAttribute("firstTryCount", firstTryCount);
    return QUIZ_RESULT_VIEW;
  }

  /**
   * Whether the buyer has answered every question for the animals currently in the cart.
   *
   * @param session
   *          the session
   *
   * @return true if checkout is allowed
   */
  public static boolean isPassed(HttpSession session) {
    return getPassedQuizSession(session) != null;
  }

  /**
   * The quiz for the animals currently in the cart, if every question has been answered.
   *
   * @param session
   *          the session
   *
   * @return the passed quiz, or null
   */
  public static QuizSession getPassedQuizSession(HttpSession session) {
    Cart cart = (Cart) session.getAttribute("cart");
    if (cart == null) {
      return null;
    }
    QuizSession quizSession = getCurrentQuizSession(session, cart);
    return quizSession != null && quizSession.isPassed() ? quizSession : null;
  }

  private static QuizSession getCurrentQuizSession(HttpSession session, Cart cart) {
    QuizSession quizSession = (QuizSession) session.getAttribute(QUIZ_SESSION);
    // the quiz is per cart animals and per user: signing in (or switching users) picks questions from that user's
    // history
    if (quizSession != null && quizSession.getProductIds().equals(getProductIds(cart))
        && Objects.equals(quizSession.getUsername(), getSignedInUsername(session))) {
      return quizSession;
    }
    return null;
  }

  private static String getSignedInUsername(HttpSession session) {
    Object bean = session.getAttribute("accountBean");
    if (bean instanceof AccountController.AccountSession) {
      AccountController.AccountSession accountSession = (AccountController.AccountSession) bean;
      return accountSession.isAuthenticated() ? accountSession.getAccount().getUsername() : null;
    }
    return null;
  }

  private static List<String> getProductIds(Cart cart) {
    Set<String> productIds = new TreeSet<>();
    Iterator<CartItem> cartItems = cart.getCartItems();
    while (cartItems.hasNext()) {
      productIds.add(cartItems.next().getItem().getProduct().getProductId());
    }
    return new ArrayList<>(productIds);
  }

  /**
   * The quiz in progress, kept in the session.
   */
  public static class QuizSession implements Serializable {

    private static final long serialVersionUID = -4123067409126738512L;

    private final List<String> productIds;
    private final String username;
    private final List<QuizQuestion> questions = new ArrayList<>();
    /** Question shown in the card of each animal, as a position within the questions about that animal. */
    private final Map<String, Integer> positions = new HashMap<>();

    public QuizSession(List<String> productIds, List<Quiz> quizList) {
      this(productIds, null, quizList);
    }

    public QuizSession(List<String> productIds, String username, List<Quiz> quizList) {
      this.productIds = new ArrayList<>(productIds);
      this.username = username;
      for (Quiz quiz : quizList) {
        questions.add(new QuizQuestion(quiz));
      }
    }

    public List<String> getProductIds() {
      return Collections.unmodifiableList(productIds);
    }

    /** The user the questions were picked for, or null if nobody was signed in. */
    public String getUsername() {
      return username;
    }

    public List<QuizQuestion> getQuestions() {
      return Collections.unmodifiableList(questions);
    }

    public int getSolvedCount() {
      int count = 0;
      for (QuizQuestion question : questions) {
        if (question.isSolved()) {
          count++;
        }
      }
      return count;
    }

    /**
     * Number of questions answered correctly on the first try (solved without any wrong choice).
     *
     * @return the first-try count
     */
    public int getFirstTryCount() {
      int count = 0;
      for (QuizQuestion question : questions) {
        if (question.isSolved() && question.getWrongCount() == 0) {
          count++;
        }
      }
      return count;
    }

    public boolean isPassed() {
      return !questions.isEmpty() && !productIds.isEmpty()
          && productIds.stream().allMatch(id -> questions.stream().anyMatch(q -> id.equals(q.getProductId())))
          && getSolvedCount() == questions.size();
    }

    /**
     * The questions grouped by animal, in quiz order, each with the question its card shows.
     *
     * @return one entry per animal
     */
    public List<AnimalQuiz> getAnimals() {
      Map<String, List<Integer>> indexesByProduct = new LinkedHashMap<>();
      for (int i = 0; i < questions.size(); i++) {
        indexesByProduct.computeIfAbsent(questions.get(i).getProductId(), key -> new ArrayList<>()).add(i);
      }
      List<AnimalQuiz> animals = new ArrayList<>();
      for (Map.Entry<String, List<Integer>> entry : indexesByProduct.entrySet()) {
        int position = positions.getOrDefault(entry.getKey(), 0);
        animals.add(new AnimalQuiz(animals.size() + 1, entry.getValue(), position));
      }
      return animals;
    }

    /**
     * The 1-based number of the animal card holding a question.
     *
     * @param index
     *          the question index (0-based)
     *
     * @return the card number
     */
    public int getAnimalNumber(int index) {
      String productId = questions.get(index).getProductId();
      for (AnimalQuiz animal : getAnimals()) {
        if (animal.getProductId().equals(productId)) {
          return animal.getNumber();
        }
      }
      return 1;
    }

    /**
     * Shows the question at {@code index} in the card of its animal. Ignored if the index belongs to another animal or
     * if an earlier question of that animal is still unsolved (no skipping ahead).
     *
     * @param index
     *          the question index (0-based)
     * @param productId
     *          the animal whose card moves
     */
    public void moveTo(int index, String productId) {
      if (index < 0 || index >= questions.size() || !questions.get(index).getProductId().equals(productId)) {
        return;
      }
      int position = 0;
      for (int i = 0; i < index; i++) {
        QuizQuestion question = questions.get(i);
        if (question.getProductId().equals(productId)) {
          if (!question.isSolved()) {
            return;
          }
          position++;
        }
      }
      positions.put(productId, position);
    }

    /**
     * The questions about one animal, shown one at a time in a single card.
     */
    public class AnimalQuiz {

      private final int number;
      private final List<Integer> indexes;
      private final int position;

      AnimalQuiz(int number, List<Integer> indexes, int position) {
        this.number = number;
        this.indexes = indexes;
        this.position = Math.max(0, Math.min(position, indexes.size() - 1));
      }

      public int getNumber() {
        return number;
      }

      public String getProductId() {
        return getCurrent().getProductId();
      }

      public String getProductName() {
        return getCurrent().getProductName();
      }

      public int getSize() {
        return indexes.size();
      }

      /** 1-based number of the shown question within this animal. */
      public int getQuestionNumber() {
        return position + 1;
      }

      /** Index (in the whole quiz) of the shown question. */
      public int getCurrentIndex() {
        return indexes.get(position);
      }

      public QuizQuestion getCurrent() {
        return questions.get(getCurrentIndex());
      }

      public int getSolvedCount() {
        int count = 0;
        for (int index : indexes) {
          if (questions.get(index).isSolved()) {
            count++;
          }
        }
        return count;
      }

      public boolean isComplete() {
        return getSolvedCount() == indexes.size();
      }

      /** Index of the previous question, or -1 on the first one. */
      public int getPreviousIndex() {
        return position > 0 ? indexes.get(position - 1) : -1;
      }

      /** Index of the next question once the shown one is solved, or -1. */
      public int getNextIndex() {
        return getCurrent().isSolved() && position < indexes.size() - 1 ? indexes.get(position + 1) : -1;
      }
    }

    /**
     * The answers to save with the order.
     *
     * @param orderId
     *          the new order id
     *
     * @return one result per solved question
     */
    public List<QuizResult> toQuizResults(int orderId) {
      List<QuizResult> results = new ArrayList<>();
      for (QuizQuestion question : questions) {
        if (question.isSolved()) {
          results.add(new QuizResult(orderId, question.quiz, question.wrongChoices));
        }
      }
      return results;
    }
  }

  /**
   * One question and the choices the buyer has tried.
   */
  public static class QuizQuestion implements Serializable {

    private static final long serialVersionUID = 6310845203496187726L;

    private final Quiz quiz;
    private final Set<Integer> wrongChoices = new LinkedHashSet<>();
    private boolean solved;

    public QuizQuestion(Quiz quiz) {
      this.quiz = quiz;
    }

    /**
     * Checks a choice. Choices already crossed out and questions already solved are ignored.
     *
     * @param choice
     *          the choice (1~4)
     *
     * @return true if the question is solved
     */
    public boolean choose(int choice) {
      if (solved || choice < 1 || choice > 4 || wrongChoices.contains(choice)) {
        return solved;
      }
      if (quiz.isCorrect(choice)) {
        solved = true;
      } else {
        wrongChoices.add(choice);
      }
      return solved;
    }

    public boolean isSolved() {
      return solved;
    }

    public int getWrongCount() {
      return wrongChoices.size();
    }

    public String getProductId() {
      return quiz.getProductId();
    }

    public String getProductName() {
      return quiz.getProductName();
    }

    public String getQuestion() {
      return quiz.getQuestion();
    }

    /**
     * The explanation, shown only after the question is solved.
     *
     * @return the explanation, or null while unsolved
     */
    public String getExplanation() {
      return solved ? quiz.getExplanation() : null;
    }

    /**
     * The choices with their state, for the page. The answer is marked only once solved.
     *
     * @return the choice states
     */
    public List<ChoiceState> getChoiceStates() {
      List<ChoiceState> states = new ArrayList<>();
      List<String> choices = quiz.getChoices();
      for (int i = 0; i < choices.size(); i++) {
        int number = i + 1;
        String status;
        if (wrongChoices.contains(number)) {
          status = ChoiceState.WRONG;
        } else if (!solved) {
          status = ChoiceState.OPEN;
        } else if (quiz.isCorrect(number)) {
          status = ChoiceState.CORRECT;
        } else {
          status = ChoiceState.CLOSED;
        }
        states.add(new ChoiceState(number, choices.get(i), status));
      }
      return states;
    }
  }

  /**
   * A choice as shown on the page.
   */
  public static class ChoiceState implements Serializable {

    private static final long serialVersionUID = 1L;

    /** Can still be chosen. */
    public static final String OPEN = "OPEN";
    /** Chosen and wrong: crossed out. */
    public static final String WRONG = "WRONG";
    /** The answer (shown once solved). */
    public static final String CORRECT = "CORRECT";
    /** Not chosen; the question is already solved. */
    public static final String CLOSED = "CLOSED";

    private final int number;
    private final String text;
    private final String status;

    public ChoiceState(int number, String text, String status) {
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
