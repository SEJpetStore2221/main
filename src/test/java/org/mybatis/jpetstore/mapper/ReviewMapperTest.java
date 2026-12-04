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
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mybatis.jpetstore.domain.Review;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.transaction.annotation.Transactional;

@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = MapperTestContext.class)
@Transactional
class ReviewMapperTest {

  @Autowired
  private ReviewMapper mapper;

  @Autowired
  private JdbcTemplate jdbcTemplate;

  @Test
  void getReviewListByProduct() {
    List<Review> reviewList = mapper.getReviewListByProduct("FI-SW-01");

    assertThat(reviewList).hasSize(2);
    assertThat(reviewList).allSatisfy(review -> {
      assertThat(review.getProductId()).isEqualTo("FI-SW-01");
      assertThat(review.getCreatedAt()).isNotNull();
    });
    assertThat(reviewList).extracting(Review::getUserId).containsExactlyInAnyOrder("j2ee", "ACID");
  }

  @Test
  void getReviewListByProductWithoutReviews() {
    assertThat(mapper.getReviewListByProduct("FI-SW-02")).isEmpty();
  }

  @Test
  void getAverageStarByProduct() {
    assertThat(mapper.getAverageStarByProduct("FI-SW-01")).isEqualTo(4.0);
    assertThat(mapper.getAverageStarByProduct("K9-BD-01")).isEqualTo(3.0);
    assertThat(mapper.getAverageStarByProduct("FI-SW-02")).isNull();
  }

  @Test
  void getReview() {
    Review review = mapper.getReview(3);

    assertThat(review.getProductId()).isEqualTo("K9-BD-01");
    assertThat(review.getUserId()).isEqualTo("ACID");
    assertThat(review.getStar()).isEqualTo(4);
    assertThat(mapper.getReview(999)).isNull();
  }

  @Test
  void insertReview() {
    Review review = new Review();
    review.setProductId("FI-SW-02");
    review.setUserId("j2ee");
    review.setStar(4);
    review.setContent("테스트 리뷰");

    mapper.insertReview(review);

    List<Review> reviewList = mapper.getReviewListByProduct("FI-SW-02");
    assertThat(reviewList).hasSize(1);
    Review saved = reviewList.get(0);
    assertThat(saved.getUserId()).isEqualTo("j2ee");
    assertThat(saved.getStar()).isEqualTo(4);
    assertThat(saved.getContent()).isEqualTo("테스트 리뷰");
    assertThat(saved.getCreatedAt()).isNotNull();
    assertThat(mapper.getAverageStarByProduct("FI-SW-02")).isEqualTo(4.0);
  }

  @Test
  void deleteReview() {
    mapper.deleteReview(1);

    assertThat(mapper.getReview(1)).isNull();
    assertThat(mapper.getReviewListByProduct("FI-SW-01")).hasSize(1);
    assertThat(mapper.getAverageStarByProduct("FI-SW-01")).isEqualTo(3.0);
  }

  @Test
  void countReviewsByUser() {
    assertThat(mapper.countReviewsByUser("j2ee", "FI-SW-01")).isEqualTo(1);
    assertThat(mapper.countReviewsByUser("j2ee", "FL-DSH-01")).isZero();
    assertThat(mapper.countReviewsByUser("ACID", "FL-DSH-01")).isEqualTo(1);
  }

  @Test
  void insertReviewRejectsSecondReviewOfSameUserAndProduct() {
    Review review = new Review();
    review.setProductId("FI-SW-01");
    review.setUserId("j2ee");
    review.setStar(1);
    review.setContent("두 번째 리뷰");

    assertThatThrownBy(() -> mapper.insertReview(review)).isInstanceOf(DuplicateKeyException.class);
  }

  // ---- AI 퀴즈 재료: 승인됨 + 아직 퀴즈 근거로 안 쓴 후기 ----
  // 샘플 후기: 1,2 = FI-SW-01 / 3,4 = K9-BD-01 / 5 = FL-DSH-01 / 6 = AV-CB-01 (모두 검수 전 = 대기)

  @Test
  void noProductIsReadyBeforeAnyApproval() {
    assertThat(mapper.getProductIdsReadyForQuiz(1)).isEmpty();
  }

  @Test
  void readyProductsCountOnlyApprovedReviews() {
    approve(1);
    approve(2);
    approve(3);
    reject(4);

    assertThat(mapper.getProductIdsReadyForQuiz(1)).containsExactly("FI-SW-01", "K9-BD-01");
    assertThat(mapper.getProductIdsReadyForQuiz(2)).containsExactly("FI-SW-01");
    assertThat(mapper.getProductIdsReadyForQuiz(3)).isEmpty();
  }

  @Test
  void unusedApprovedReviewsAreOldestFirstAndSkipRejectedAndPending() {
    approve(1);
    approve(2);
    approve(3);
    reject(4);

    assertThat(mapper.getUnusedApprovedReviews("FI-SW-01", 100)).extracting(Review::getReviewId).containsExactly(1, 2);
    assertThat(mapper.getUnusedApprovedReviews("K9-BD-01", 100)).extracting(Review::getReviewId).containsExactly(3);
    assertThat(mapper.getUnusedApprovedReviews("FL-DSH-01", 100)).isEmpty();
  }

  @Test
  void unusedApprovedReviewsFillReviewFields() {
    approve(1);

    Review review = mapper.getUnusedApprovedReviews("FI-SW-01", 100).get(0);

    assertThat(review.getProductId()).isEqualTo("FI-SW-01");
    assertThat(review.getUserId()).isEqualTo("j2ee");
    assertThat(review.getStar()).isEqualTo(5);
    assertThat(review.getContent()).isNotBlank();
    assertThat(review.getCreatedAt()).isNotNull();
  }

  @Test
  void unusedApprovedReviewsRespectLimit() {
    approve(1);
    approve(2);

    assertThat(mapper.getUnusedApprovedReviews("FI-SW-01", 1)).extracting(Review::getReviewId).containsExactly(1);
  }

  @Test
  void reviewsAlreadyUsedForQuizAreSkipped() {
    approve(1);
    approve(2);

    useAsQuizSource(1);

    assertThat(mapper.getUnusedApprovedReviews("FI-SW-01", 100)).extracting(Review::getReviewId).containsExactly(2);
    assertThat(mapper.getProductIdsReadyForQuiz(2)).isEmpty();
    assertThat(mapper.getProductIdsReadyForQuiz(1)).containsExactly("FI-SW-01");
  }

  private void approve(int reviewId) {
    moderate(reviewId, 1, null);
  }

  private void reject(int reviewId) {
    moderate(reviewId, 0, "상품과 관련 없는 내용");
  }

  private void moderate(int reviewId, int approved, String reason) {
    jdbcTemplate.update("INSERT INTO adminuser(userid) VALUES ('ACID') ON CONFLICT DO NOTHING");
    jdbcTemplate.update(
        "INSERT INTO review_moderation(reviewid, is_approved, reviewed_by, rejection_reason) VALUES (?, ?, 'ACID', ?)",
        reviewId, approved, reason);
  }

  /**
   * Records the review as the source of an AI quiz candidate, the way ReviewQuizCandidateService.submit does.
   */
  private void useAsQuizSource(int reviewId) {
    Integer candidateId = jdbcTemplate.queryForObject(
        "INSERT INTO review_ai_quiz(productid, question, choice1, choice2, choice3, choice4, answer, explanation)"
            + " SELECT productid, '문제', '보기1', '보기2', '보기3', '보기4', 1, '해설' FROM review WHERE reviewid = ?"
            + " RETURNING candidateid",
        Integer.class, reviewId);
    jdbcTemplate
        .update(
            "INSERT INTO review_ai_quiz_source(candidateid, original_reviewid, reviewid, source_author, source_content)"
                + " SELECT ?, reviewid, reviewid, userid, content FROM review WHERE reviewid = ?",
            candidateId, reviewId);
  }

}