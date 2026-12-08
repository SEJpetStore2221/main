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
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

import org.mybatis.jpetstore.domain.Review;
import org.mybatis.jpetstore.domain.ReviewQuizCandidate;
import org.mybatis.jpetstore.mapper.ReviewMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Turns approved reviews that were not used yet into AI quiz candidates for the admin to check.
 */
@Service
public class ReviewQuizGenerationService {

  /** A product needs at least this many unused approved reviews before a quiz is written. */
  static final int MIN_REVIEWS = 3;

  /** ReviewQuizCandidateService.submit accepts at most 100 source reviews. */
  static final int MAX_REVIEWS = 100;

  private static final Logger log = LoggerFactory.getLogger(ReviewQuizGenerationService.class);

  private final ReviewMapper reviewMapper;
  private final ReviewQuizWriter writer;
  private final ReviewQuizCandidateService candidateService;
  private final Random random = new Random();

  /** True while generate() runs, so a double click or a second admin cannot send the same reviews twice. */
  // ponytail: guards one server only; with several servers, lock in the DB instead
  private final AtomicBoolean running = new AtomicBoolean();

  public ReviewQuizGenerationService(ReviewMapper reviewMapper, ReviewQuizWriter writer,
      ReviewQuizCandidateService candidateService) {
    this.reviewMapper = reviewMapper;
    this.writer = writer;
    this.candidateService = candidateService;
  }

  /** Whether Claude is configured (ANTHROPIC_API_KEY). Without it {@link #generate()} writes nothing. */
  public boolean isAvailable() {
    return writer.isAvailable();
  }

  /**
   * Writes one candidate per ready product.
   *
   * @return how many candidates were submitted
   *
   * @throws IllegalStateException
   *           when another generate() is still running
   */
  public int generate() {
    if (!running.compareAndSet(false, true)) {
      throw new IllegalStateException("이미 AI 퀴즈를 만들고 있습니다. 잠시 후 다시 확인해주세요.");
    }
    try {
      int submitted = 0;
      for (String productId : reviewMapper.getProductIdsReadyForQuiz(MIN_REVIEWS)) {
        if (generateFor(productId)) {
          submitted++;
        }
      }
      return submitted;
    } finally {
      running.set(false);
    }
  }

  boolean generateFor(String productId) {
    List<Review> reviews = reviewMapper.getUnusedApprovedReviews(productId, MAX_REVIEWS);
    Optional<QuizDraft> draft = writer.write(productId, reviews);
    if (draft.isEmpty()) {
      return false;
    }
    List<Integer> usedIds = draft.get().usedReviewIds();
    if (!isFromSentReviews(usedIds, reviews)) {
      log.warn("Claude cited reviews that were not sent for {}", productId);
      return false;
    }
    try {
      candidateService.submit(UUID.randomUUID().toString(), toCandidate(productId, shuffleChoices(draft.get(), random)),
          usedIds);
      return true;
    } catch (IllegalArgumentException e) {
      log.warn("Quiz candidate for {} was rejected: {}", productId, e.getMessage());
      return false;
    }
  }

  /** usedIds must be non-empty and every id must be one of the reviews we sent. */
  static boolean isFromSentReviews(List<Integer> usedIds, List<Review> sent) {
    if (usedIds == null || usedIds.isEmpty()) {
      return false;
    }

    Set<Integer> sentIds = new HashSet<>();
    for (Review review : sent) {
      sentIds.add(review.getReviewId());
    }

    for (Integer id : usedIds) {
      if (!sentIds.contains(id)) {
        return false;
      }
    }
    return true;
  }

  static ReviewQuizCandidate toCandidate(String productId, QuizDraft draft) {
    ReviewQuizCandidate candidate = new ReviewQuizCandidate();
    candidate.setProductId(productId);
    candidate.setQuestion(draft.question());
    candidate.setChoice1(draft.choice1());
    candidate.setChoice2(draft.choice2());
    candidate.setChoice3(draft.choice3());
    candidate.setChoice4(draft.choice4());
    candidate.setAnswer(draft.answer());
    candidate.setExplanation(draft.explanation());
    return candidate;
  }

  /**
   * Puts the choices in a random order and moves the answer number with them, so the correct choice is not always in
   * the same place. A draft with an answer outside 1~4 is returned as is; submit rejects it later.
   */
  static QuizDraft shuffleChoices(QuizDraft draft, Random random) {
    if (draft.answer() < 1 || draft.answer() > 4) {
      return draft;
    }
    List<String> choices = Arrays.asList(draft.choice1(), draft.choice2(), draft.choice3(), draft.choice4());
    List<Integer> order = new ArrayList<>(List.of(0, 1, 2, 3));
    Collections.shuffle(order, random);
    int answer = order.indexOf(draft.answer() - 1) + 1;

    return new QuizDraft(draft.question(), choices.get(order.get(0)), choices.get(order.get(1)),
        choices.get(order.get(2)), choices.get(order.get(3)), answer, draft.explanation(), draft.usedReviewIds());
  }

}