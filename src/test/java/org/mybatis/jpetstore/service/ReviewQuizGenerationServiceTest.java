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
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mybatis.jpetstore.domain.Review;
import org.mybatis.jpetstore.domain.ReviewQuizCandidate;
import org.mybatis.jpetstore.mapper.ReviewMapper;

@ExtendWith(MockitoExtension.class)
class ReviewQuizGenerationServiceTest {

  @Mock
  private ReviewMapper reviewMapper;

  @Mock
  private ReviewQuizWriter writer;

  @Mock
  private ReviewQuizCandidateService candidateService;

  @InjectMocks
  private ReviewQuizGenerationService service;

  @Test
  void generateSubmitsCandidateWithOnlyTheReviewsClaudeUsed() {
    List<Review> reviews = reviews("FI-SW-01", 1, 2, 5);
    when(reviewMapper.getProductIdsReadyForQuiz(3)).thenReturn(List.of("FI-SW-01"));
    when(reviewMapper.getUnusedApprovedReviews("FI-SW-01", 100)).thenReturn(reviews);
    when(writer.write("FI-SW-01", reviews)).thenReturn(Optional.of(draft(List.of(1, 2))));

    int submitted = service.generate();

    assertThat(submitted).isEqualTo(1);
    ArgumentCaptor<ReviewQuizCandidate> candidate = ArgumentCaptor.forClass(ReviewQuizCandidate.class);
    verify(candidateService).submit(anyString(), candidate.capture(), eq(List.of(1, 2)));
    assertThat(candidate.getValue().getProductId()).isEqualTo("FI-SW-01");
    assertThat(candidate.getValue().getQuestion()).isEqualTo("엔젤피시의 수질 관리로 알맞은 것은?");
    // choices are shuffled, but the answer number must still point at the correct choice
    assertThat(candidate.getValue().getChoices().get(candidate.getValue().getAnswer() - 1)).isEqualTo("정기적으로 수질을 확인한다");
  }

  @Test
  void generateUsesNewRequestIdEveryTime() {
    List<Review> reviews = reviews("FI-SW-01", 1, 2, 5);
    when(reviewMapper.getProductIdsReadyForQuiz(3)).thenReturn(List.of("FI-SW-01"));
    when(reviewMapper.getUnusedApprovedReviews("FI-SW-01", 100)).thenReturn(reviews);
    when(writer.write("FI-SW-01", reviews)).thenReturn(Optional.of(draft(List.of(1))));

    service.generate();
    service.generate();

    ArgumentCaptor<String> requestIds = ArgumentCaptor.forClass(String.class);
    verify(candidateService, times(2)).submit(requestIds.capture(), any(), anyList());
    assertThat(requestIds.getAllValues()).doesNotHaveDuplicates().allSatisfy(id -> assertThat(id).isNotBlank());
  }

  @Test
  void generateDoesNothingWhenNoProductIsReady() {
    when(reviewMapper.getProductIdsReadyForQuiz(3)).thenReturn(List.of());

    assertThat(service.generate()).isZero();

    verify(writer, never()).write(anyString(), anyList());
    verify(candidateService, never()).submit(anyString(), any(), anyList());
  }

  @Test
  void generateSkipsProductWhenClaudeGivesNoDraft() {
    List<Review> reviews = reviews("FI-SW-01", 1, 2, 5);
    when(reviewMapper.getProductIdsReadyForQuiz(3)).thenReturn(List.of("FI-SW-01"));
    when(reviewMapper.getUnusedApprovedReviews("FI-SW-01", 100)).thenReturn(reviews);
    when(writer.write("FI-SW-01", reviews)).thenReturn(Optional.empty());

    assertThat(service.generate()).isZero();

    verify(candidateService, never()).submit(anyString(), any(), anyList());
  }

  @Test
  void generateSkipsProductWhenClaudeCitesReviewThatWasNotSent() {
    List<Review> reviews = reviews("FI-SW-01", 1, 2, 5);
    when(reviewMapper.getProductIdsReadyForQuiz(3)).thenReturn(List.of("FI-SW-01"));
    when(reviewMapper.getUnusedApprovedReviews("FI-SW-01", 100)).thenReturn(reviews);
    when(writer.write("FI-SW-01", reviews)).thenReturn(Optional.of(draft(List.of(1, 7))));

    assertThat(service.generate()).isZero();

    verify(candidateService, never()).submit(anyString(), any(), anyList());
  }

  @Test
  void generateKeepsGoingWhenOneCandidateIsRejected() {
    List<Review> fish = reviews("FI-SW-01", 1, 2, 5);
    List<Review> dog = reviews("K9-BD-01", 3, 4, 6);
    when(reviewMapper.getProductIdsReadyForQuiz(3)).thenReturn(List.of("FI-SW-01", "K9-BD-01"));
    when(reviewMapper.getUnusedApprovedReviews("FI-SW-01", 100)).thenReturn(fish);
    when(reviewMapper.getUnusedApprovedReviews("K9-BD-01", 100)).thenReturn(dog);
    when(writer.write("FI-SW-01", fish)).thenReturn(Optional.of(draft(List.of(1))));
    when(writer.write("K9-BD-01", dog)).thenReturn(Optional.of(draft(List.of(3))));
    when(
        candidateService.submit(anyString(), argThat(c -> c != null && "FI-SW-01".equals(c.getProductId())), anyList()))
            .thenThrow(new IllegalArgumentException("정답은 1~4여야 합니다."));

    assertThat(service.generate()).isEqualTo(1);

    verify(candidateService).submit(anyString(), argThat(c -> c != null && "K9-BD-01".equals(c.getProductId())),
        eq(List.of(3)));
  }

  @Test
  void generateRefusesASecondRunWhileTheFirstIsStillWriting() throws Exception {
    List<Review> reviews = reviews("FI-SW-01", 1, 2, 5);
    when(reviewMapper.getProductIdsReadyForQuiz(3)).thenReturn(List.of("FI-SW-01"));
    when(reviewMapper.getUnusedApprovedReviews("FI-SW-01", 100)).thenReturn(reviews);
    CountDownLatch writing = new CountDownLatch(1);
    CountDownLatch release = new CountDownLatch(1);
    when(writer.write("FI-SW-01", reviews)).thenAnswer(call -> {
      writing.countDown();
      release.await(5, TimeUnit.SECONDS);
      return Optional.of(draft(List.of(1)));
    });

    CompletableFuture<Integer> first = CompletableFuture.supplyAsync(service::generate);
    assertThat(writing.await(5, TimeUnit.SECONDS)).isTrue();

    // a double click while Claude is still writing must not send the same reviews again
    assertThatThrownBy(service::generate).isInstanceOf(IllegalStateException.class);

    release.countDown();
    assertThat(first.get(5, TimeUnit.SECONDS)).isEqualTo(1);
    // once the first run ends, the button works again
    assertThat(service.generate()).isEqualTo(1);
    verify(candidateService, times(2)).submit(anyString(), any(), anyList());
  }

  @Test
  void isFromSentReviewsAcceptsOnlyIdsThatWereSent() {
    List<Review> sent = reviews("FI-SW-01", 1, 2, 5);

    assertThat(ReviewQuizGenerationService.isFromSentReviews(List.of(1, 2), sent)).isTrue();
    assertThat(ReviewQuizGenerationService.isFromSentReviews(List.of(5), sent)).isTrue();
    assertThat(ReviewQuizGenerationService.isFromSentReviews(List.of(1, 7), sent)).isFalse();
    assertThat(ReviewQuizGenerationService.isFromSentReviews(List.of(), sent)).isFalse();
    assertThat(ReviewQuizGenerationService.isFromSentReviews(null, sent)).isFalse();
    List<Integer> withNull = new ArrayList<>();
    withNull.add(null);
    assertThat(ReviewQuizGenerationService.isFromSentReviews(withNull, sent)).isFalse();
  }

  @Test
  void toCandidateTakesProductIdFromCallerNotFromClaude() {
    ReviewQuizCandidate candidate = ReviewQuizGenerationService.toCandidate("FI-SW-01", draft(List.of(1)));

    assertThat(candidate.getProductId()).isEqualTo("FI-SW-01");
    assertThat(candidate.getQuestion()).isEqualTo("엔젤피시의 수질 관리로 알맞은 것은?");
    assertThat(candidate.getChoice1()).isEqualTo("수돗물을 바로 넣는다");
    assertThat(candidate.getChoice4()).isEqualTo("물을 갈지 않는다");
    assertThat(candidate.getAnswer()).isEqualTo(2);
    assertThat(candidate.getExplanation()).isEqualTo("후기에서 수질 관리가 까다롭다는 의견이 많았어요.");
  }

  @Test
  void isAvailableFollowsTheWriter() {
    when(writer.isAvailable()).thenReturn(false);

    assertThat(service.isAvailable()).isFalse();
  }

  @Test
  void shuffleChoicesKeepsTheCorrectChoiceAndAllChoices() {
    QuizDraft draft = draft(List.of(1));

    for (int seed = 0; seed < 20; seed++) {
      QuizDraft shuffled = ReviewQuizGenerationService.shuffleChoices(draft, new Random(seed));

      List<String> choices = List.of(shuffled.choice1(), shuffled.choice2(), shuffled.choice3(), shuffled.choice4());
      assertThat(choices).containsExactlyInAnyOrder("수돗물을 바로 넣는다", "정기적으로 수질을 확인한다", "먹이를 많이 준다", "물을 갈지 않는다");
      assertThat(choices.get(shuffled.answer() - 1)).isEqualTo("정기적으로 수질을 확인한다");
      assertThat(shuffled.question()).isEqualTo(draft.question());
      assertThat(shuffled.explanation()).isEqualTo(draft.explanation());
      assertThat(shuffled.usedReviewIds()).isEqualTo(draft.usedReviewIds());
    }
  }

  @Test
  void shuffleChoicesSpreadsTheAnswerOverAllPositions() {
    Set<Integer> positions = new HashSet<>();
    Random random = new Random(42);
    for (int i = 0; i < 200; i++) {
      positions.add(ReviewQuizGenerationService.shuffleChoices(draft(List.of(1)), random).answer());
    }

    assertThat(positions).containsExactlyInAnyOrder(1, 2, 3, 4);
  }

  @Test
  void shuffleChoicesLeavesAnInvalidAnswerForSubmitToReject() {
    QuizDraft broken = new QuizDraft("q", "a", "b", "c", "d", 5, "e", List.of(1));

    assertThat(ReviewQuizGenerationService.shuffleChoices(broken, new Random(1))).isSameAs(broken);
  }

  private static QuizDraft draft(List<Integer> usedReviewIds) {
    return new QuizDraft("엔젤피시의 수질 관리로 알맞은 것은?", "수돗물을 바로 넣는다", "정기적으로 수질을 확인한다", "먹이를 많이 준다", "물을 갈지 않는다", 2,
        "후기에서 수질 관리가 까다롭다는 의견이 많았어요.", usedReviewIds);
  }

  private static List<Review> reviews(String productId, int... reviewIds) {
    List<Review> reviews = new ArrayList<>();
    for (int reviewId : reviewIds) {
      Review review = new Review();
      review.setReviewId(reviewId);
      review.setProductId(productId);
      review.setStar(4);
      review.setContent("후기 " + reviewId);
      reviews.add(review);
    }
    return reviews;
  }

}