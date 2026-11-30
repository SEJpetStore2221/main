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

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mybatis.jpetstore.domain.ReviewQuizCandidate;
import org.mybatis.jpetstore.domain.ReviewQuizSource;
import org.mybatis.jpetstore.service.AdminAccessService;
import org.mybatis.jpetstore.service.AdminQuizService;
import org.mybatis.jpetstore.service.ReviewQuizCandidateService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = MapperTestContext.class)
@Transactional
class AdminQuizMapperTest {
  @Autowired
  AdminQuizMapper mapper;
  @Autowired
  AdminAccessMapper access;
  @Autowired
  ReviewMapper reviews;
  @Autowired
  JdbcTemplate jdbc;
  private AdminQuizService admin;
  private ReviewQuizCandidateService intake;

  @BeforeEach
  void setup() {
    jdbc.update("insert into adminuser(userid) values ('j2ee')");
    jdbc.update("insert into review_moderation(reviewid,is_approved,reviewed_by) values(1,1,'j2ee')");
    admin = new AdminQuizService(mapper, new AdminAccessService(access));
    intake = new ReviewQuizCandidateService(mapper);
  }

  private ReviewQuizCandidate candidate() {
    ReviewQuizCandidate q = new ReviewQuizCandidate();
    q.setProductId("FI-SW-01");
    q.setQuestion("사육 시 주의할 점은?");
    q.setChoice1("보기1");
    q.setChoice2("보기2");
    q.setChoice3("보기3");
    q.setChoice4("보기4");
    q.setAnswer(2);
    q.setExplanation("후기를 바탕으로 작성한 해설");
    return q;
  }

  private int submit() {
    return intake.submit(candidate(), Collections.singletonList(1));
  }

  @Test
  void existingAndFutureManualQuizzesAreExcluded() {
    int baseCount = jdbc.queryForObject("select count(*) from quiz", Integer.class);
    assertThat(baseCount).isPositive();
    assertThat(admin.count("PENDING")).isZero();
    jdbc.update(
        "insert into quiz select quizid+10000,productid,question,choice1,choice2,choice3,choice4,answer,explanation from quiz order by quizid limit 1");
    assertThat(admin.list("j2ee", "PENDING", 1, "ID_ASC", "")).isEmpty();
    assertThat(intake.getApprovedByProduct("FI-SW-01")).isEmpty();
    submit();
    assertThat(jdbc.queryForObject("select count(*) from quiz", Integer.class)).isEqualTo(baseCount + 1);
  }

  @Test
  void candidateAndSourcesAreRegisteredWithSnapshots() {
    int id = intake.submit(candidate(), Arrays.asList(1, 1));
    assertThat(id).isPositive();
    ReviewQuizCandidate q = admin.getCandidate("j2ee", id);
    assertThat(q.getStatus()).isEqualTo("PENDING");
    assertThat(q.getVersion()).isZero();
    assertThat(q.getChoices()).hasSize(4);
    assertThat(q.getAnswer()).isEqualTo(2);
    assertThat(q.getProductName()).isNotBlank();
    List<ReviewQuizSource> sources = admin.getSources("j2ee", id);
    assertThat(sources).hasSize(1);
    assertThat(sources.get(0).getSourceStatus()).isEqualTo("APPROVED");
    assertThat(sources.get(0).getSourceContent()).isNotBlank();
  }

  @Test
  void lifecycleVersionConflictAndApprovedHandoff() {
    int id = submit();
    assertThat(admin.moderate("j2ee", id, 1, null, 0)).isTrue();
    assertThat(intake.getApprovedByProduct("FI-SW-01")).extracting(ReviewQuizCandidate::getCandidateId)
        .containsExactly(id);
    long version = mapper.getVersion(id);
    assertThat(admin.moderate("j2ee", id, 1, null, version)).isFalse();
    assertThat(mapper.getVersion(id)).isEqualTo(version);
    assertThatThrownBy(() -> admin.moderate("j2ee", id, 0, "오래된 화면", 0)).isInstanceOf(ResponseStatusException.class)
        .hasMessageContaining("409");
    assertThat(admin.moderate("j2ee", id, 0, "정답 근거가 부족함", version)).isTrue();
    assertThat(intake.getApprovedByProduct("FI-SW-01")).isEmpty();
    assertThat(admin.getCandidate("j2ee", id).getRejectionReason()).isEqualTo("정답 근거가 부족함");
    admin.moderate("j2ee", id, 1, null, mapper.getVersion(id));
    assertThat(admin.getCandidate("j2ee", id).getRejectionReason()).isNull();
  }

  @Test
  void sourceSnapshotSurvivesReviewDeletion() {
    int id = submit();
    String original = mapper.getSources(id).get(0).getSourceContent();
    reviews.deleteReview(1);
    ReviewQuizSource source = mapper.getSources(id).get(0);
    assertThat(source.getReviewId()).isNull();
    assertThat(source.getOriginalReviewId()).isEqualTo(1);
    assertThat(source.getSourceContent()).isEqualTo(original);
    assertThat(source.getSourceStatus()).isEqualTo("DELETED");
  }

  @Test
  void sourceMustBeApprovedAndMatchProduct() {
    assertThatThrownBy(() -> intake.submit(candidate(), Collections.singletonList(2)))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> intake.submit(candidate(), Collections.singletonList(3)))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> intake.submit(candidate(), Arrays.asList(1, 2)))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> intake.submit(candidate(), Collections.emptyList()))
        .isInstanceOf(IllegalArgumentException.class);
    assertThat(admin.count("PENDING")).isZero();
  }

  @Test
  void nonAdminInvalidInputAndMissingEvidenceAreRejected() {
    int id = submit();
    assertThatThrownBy(() -> admin.getCandidate("ACID", id)).isInstanceOf(ResponseStatusException.class);
    assertThatThrownBy(() -> admin.moderate("ACID", id, 1, null, 0)).isInstanceOf(ResponseStatusException.class);
    assertThatThrownBy(() -> admin.moderate("j2ee", id, 0, " ", 0)).isInstanceOf(ResponseStatusException.class);
    assertThatThrownBy(() -> admin.moderate("j2ee", id, 2, null, 0)).isInstanceOf(ResponseStatusException.class);
    assertThatThrownBy(() -> admin.getCandidate("j2ee", 999999)).isInstanceOf(ResponseStatusException.class);
    ReviewQuizCandidate noEvidence = candidate();
    mapper.insertCandidate(noEvidence);
    assertThatThrownBy(() -> admin.moderate("j2ee", noEvidence.getCandidateId(), 1, null, 0))
        .isInstanceOf(ResponseStatusException.class);
    assertThat(mapper.getVersion(noEvidence.getCandidateId())).isNull();
  }

  @Test
  void searchSortAndPaginationAreConsistent() {
    for (int i = 0; i < 23; i++) {
      ReviewQuizCandidate q = candidate();
      q.setQuestion("문제 " + i);
      intake.submit(q, Collections.singletonList(1));
    }
    assertThat(admin.count("PENDING", "문제")).isEqualTo(23);
    assertThat(admin.list("j2ee", "PENDING", 1, "ID_ASC", "문제")).hasSize(20)
        .extracting(ReviewQuizCandidate::getCandidateId).isSorted();
    assertThat(admin.list("j2ee", "PENDING", 2, "ID_DESC", "문제")).hasSize(3)
        .extracting(ReviewQuizCandidate::getCandidateId).isSortedAccordingTo(java.util.Comparator.reverseOrder());
    assertThat(admin.count("PENDING", "%'")).isZero();
    assertThatThrownBy(() -> admin.list("j2ee", "INVALID", 1)).isInstanceOf(ResponseStatusException.class);
    assertThatThrownBy(() -> admin.list("j2ee", "PENDING", 1, "STAR_DESC", ""))
        .isInstanceOf(ResponseStatusException.class);
  }

  @Test
  void questionValidationDoesNotCreateCandidates() {
    ReviewQuizCandidate q = candidate();
    q.setAnswer(0);
    assertThatThrownBy(() -> intake.submit(q, Collections.singletonList(1)))
        .isInstanceOf(IllegalArgumentException.class);
    q.setAnswer(1);
    q.setQuestion(" ");
    assertThatThrownBy(() -> intake.submit(q, Collections.singletonList(1)))
        .isInstanceOf(IllegalArgumentException.class);
    assertThat(admin.count("PENDING")).isZero();
  }

  @Test
  void requestIdRetriesAreIdempotentAndConflictingPayloadIsRejected() {
    int id = intake.submit("generation-1", candidate(), Arrays.asList(1, 1));
    assertThat(intake.submit("generation-1", candidate(), Collections.singletonList(1))).isEqualTo(id);
    assertThat(admin.count("PENDING")).isEqualTo(1);
    assertThat(mapper.getSources(id)).hasSize(1);
    ReviewQuizCandidate changed = candidate();
    changed.setQuestion("다른 문제");
    assertThatThrownBy(() -> intake.submit("generation-1", changed, Collections.singletonList(1)))
        .isInstanceOf(IllegalArgumentException.class);
    reviews.deleteReview(1);
    assertThat(intake.submit("generation-1", candidate(), Collections.singletonList(1))).isEqualTo(id);
    assertThat(mapper.getSources(id).get(0).isChanged()).isTrue();
  }

  @Test
  void legacyRegistrationAlsoDeduplicatesExactPayload() {
    int id = submit();
    assertThat(submit()).isEqualTo(id);
    assertThat(admin.count("PENDING")).isEqualTo(1);
  }

  @Test
  void publicationHandoffUsesExactContentAndLatestApprovalVersion() {
    int id = submit();
    int quizId = 100001;
    jdbc.update("insert into quiz(quizid,productid,question,choice1,choice2,choice3,choice4,answer,explanation) "
        + "select ?,productid,question,choice1,choice2,choice3,choice4,answer,explanation from review_ai_quiz where candidateid=?",
        quizId, id);
    assertThatThrownBy(() -> intake.linkPublishedQuiz(id, quizId, 0)).isInstanceOf(IllegalArgumentException.class);
    admin.moderate("j2ee", id, 1, null, 0);
    long approvedVersion = mapper.getVersion(id);
    assertThatThrownBy(() -> intake.linkPublishedQuiz(id, 1, approvedVersion))
        .isInstanceOf(IllegalArgumentException.class);
    intake.linkPublishedQuiz(id, quizId, approvedVersion);
    assertThat(intake.getEligiblePublishedQuizIds("FI-SW-01")).containsExactly(quizId);
    assertThat(admin.getCandidate("j2ee", id).getPublicationCurrent()).isTrue();
    admin.moderate("j2ee", id, 0, "근거 재확인", approvedVersion);
    assertThat(intake.getEligiblePublishedQuizIds("FI-SW-01")).isEmpty();
    admin.moderate("j2ee", id, 1, null, mapper.getVersion(id));
    assertThat(intake.getEligiblePublishedQuizIds("FI-SW-01")).isEmpty();
    assertThatThrownBy(() -> intake.linkPublishedQuiz(id, quizId, approvedVersion))
        .isInstanceOf(IllegalArgumentException.class);
    intake.linkPublishedQuiz(id, quizId, mapper.getVersion(id));
    assertThat(intake.getEligiblePublishedQuizIds("FI-SW-01")).containsExactly(quizId);
    jdbc.update("update quiz set question='직접 변경된 문제' where quizid=?", quizId);
    assertThat(intake.getEligiblePublishedQuizIds("FI-SW-01")).isEmpty();
  }
}
