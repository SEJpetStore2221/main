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

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.TreeSet;

import org.mybatis.jpetstore.domain.Quiz;
import org.mybatis.jpetstore.domain.Review;
import org.mybatis.jpetstore.domain.ReviewQuizCandidate;
import org.mybatis.jpetstore.domain.ReviewQuizSource;
import org.mybatis.jpetstore.mapper.AdminQuizMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Intake for the existing generator and publication of currently approved review-based candidates. */
@Service
public class ReviewQuizCandidateService {
  private final AdminQuizMapper mapper;

  public ReviewQuizCandidateService(AdminQuizMapper mapper) {
    this.mapper = mapper;
  }

  private void text(String value, int max) {
    if (value == null || value.trim().isEmpty() || value.length() > max)
      throw new IllegalArgumentException("문제·보기·해설은 비어 있을 수 없으며 길이 제한을 지켜야 합니다.");
  }

  @Transactional
  public int submit(ReviewQuizCandidate candidate, List<Integer> sourceReviewIds) {
    validate(candidate, sourceReviewIds);
    String hash = payloadHash(candidate, sourceReviewIds);
    return submit("legacy-" + hash, candidate, sourceReviewIds);
  }

  private void validate(ReviewQuizCandidate candidate, List<Integer> sourceReviewIds) {
    if (candidate == null)
      throw new IllegalArgumentException("후기 AI 퀴즈 후보가 필요합니다.");
    text(candidate.getProductId(), 10);
    text(candidate.getQuestion(), 255);
    for (String choice : candidate.getChoices())
      text(choice, 255);
    text(candidate.getExplanation(), 500);
    if (candidate.getAnswer() < 1 || candidate.getAnswer() > 4)
      throw new IllegalArgumentException("정답은 1~4여야 합니다.");
    if (sourceReviewIds == null || sourceReviewIds.isEmpty() || sourceReviewIds.size() > 100
        || sourceReviewIds.contains(null))
      throw new IllegalArgumentException("근거 후기 1~100개가 필요합니다.");
  }

  @Transactional
  public int submit(String requestId, ReviewQuizCandidate candidate, List<Integer> sourceReviewIds) {
    validate(candidate, sourceReviewIds);
    if (requestId == null || requestId.trim().isEmpty() || requestId.trim().length() > 100)
      throw new IllegalArgumentException("생성 요청 ID는 1~100자로 입력하세요.");
    requestId = requestId.trim();
    String hash = payloadHash(candidate, sourceReviewIds);
    ReviewQuizCandidate existing = mapper.getByRequestId(requestId);
    if (existing != null)
      return replay(existing, candidate, hash);
    candidate.setGenerationRequestId(requestId);
    candidate.setGenerationPayloadHash(hash);
    mapper.lockProductContent(candidate.getProductId());
    List<Review> sources = new ArrayList<>();
    for (Integer id : new TreeSet<>(sourceReviewIds)) {
      Review review = mapper.lockApprovedSource(id, candidate.getProductId());
      if (review == null)
        throw new IllegalArgumentException("동일 상품의 통과한 후기만 근거로 사용할 수 있습니다.");
      sources.add(review);
    }
    if (mapper.insertCandidate(candidate) == 0) {
      return replay(mapper.getByRequestId(requestId), candidate, hash);
    }
    for (Review source : sources)
      mapper.insertSource(candidate.getCandidateId(), source);
    return candidate.getCandidateId();
  }

  private int replay(ReviewQuizCandidate existing, ReviewQuizCandidate requested, String hash) {
    if (existing == null || !hash.equals(existing.getGenerationPayloadHash()))
      throw new IllegalArgumentException("같은 생성 요청 ID에 다른 문제나 근거 후기를 사용할 수 없습니다.");
    requested.setCandidateId(existing.getCandidateId());
    return existing.getCandidateId();
  }

  private String payloadHash(ReviewQuizCandidate candidate, List<Integer> sourceIds) {
    try {
      ByteArrayOutputStream bytes = new ByteArrayOutputStream();
      DataOutputStream out = new DataOutputStream(bytes);
      out.writeUTF(candidate.getProductId());
      out.writeUTF(candidate.getQuestion());
      for (String choice : candidate.getChoices())
        out.writeUTF(choice);
      out.writeInt(candidate.getAnswer());
      out.writeUTF(candidate.getExplanation());
      for (Integer id : new TreeSet<>(sourceIds))
        out.writeInt(id);
      byte[] hash = MessageDigest.getInstance("SHA-256").digest(bytes.toByteArray());
      return HexFormat.of().formatHex(hash);
    } catch (IOException | NoSuchAlgorithmException ex) {
      throw new IllegalStateException(ex);
    }
  }

  /** Called by the publishing owner in the same transaction as quiz creation. Does not write quiz rows. */
  @Transactional
  public void linkPublishedQuiz(int candidateId, int quizId, long expectedVersion) {
    ReviewQuizCandidate initial = mapper.getCandidate(candidateId);
    if (initial == null)
      throw new IllegalArgumentException("후보가 없습니다.");
    mapper.lockProductContent(initial.getProductId());
    if (mapper.lockCandidate(candidateId) == null)
      throw new IllegalArgumentException("후보가 없습니다.");
    ReviewQuizCandidate candidate = mapper.getCandidate(candidateId);
    if (!"APPROVED".equals(candidate.getStatus()) || candidate.getVersion() != expectedVersion)
      throw new IllegalArgumentException("현재 통과한 검수 버전만 연결할 수 있습니다.");
    Quiz quiz = mapper.lockPublishedQuiz(quizId);
    if (quiz == null || !candidate.getProductId().equals(quiz.getProductId())
        || !candidate.getQuestion().equals(quiz.getQuestion()) || !candidate.getChoices().equals(quiz.getChoices())
        || candidate.getAnswer() != quiz.getAnswer() || !candidate.getExplanation().equals(quiz.getExplanation()))
      throw new IllegalArgumentException("후보와 동일한 상품·문제·보기·정답·해설의 출제 퀴즈만 연결할 수 있습니다.");
    Integer linked = mapper.getLinkedQuizId(candidateId);
    Integer owner = mapper.getLinkedCandidateId(quizId);
    if ((linked != null && linked != quizId) || (owner != null && owner != candidateId))
      throw new IllegalArgumentException("이미 다른 후보 또는 출제 퀴즈와 연결되어 있습니다.");
    mapper.markReviewQuiz(quizId);
    mapper.linkPublishedQuiz(candidateId, quizId, expectedVersion);
  }

  public List<Integer> getEligiblePublishedQuizIds(String productId) {
    return mapper.getEligiblePublishedQuizIds(productId);
  }

  public List<ReviewQuizCandidate> getApprovedByProduct(String productId) {
    return mapper.getApprovedByProduct(productId);
  }

  @Transactional
  public void publishApprovedByProduct(String productId) {
    mapper.lockProductContent(productId);
    for (ReviewQuizCandidate initial : mapper.getApprovedByProduct(productId)) {
      mapper.lockCandidate(initial.getCandidateId());
      if (!mapper.isCurrentApproval(initial.getCandidateId()))
        continue;
      ReviewQuizCandidate candidate = mapper.getCandidate(initial.getCandidateId());
      if (candidate.getPublicationCurrent())
        continue;
      if (candidate.getPublishedQuizId() == null)
        mapper.publishCandidate(candidate);
      else
        mapper.refreshPublished(candidate);
      mapper.linkPublishedQuiz(candidate.getCandidateId(), candidate.getPublishedQuizId(), candidate.getVersion());
    }
  }

  /** Locks the published review quiz and its source reviews until the order is saved. Base quizzes are skipped. */
  public void lockForCheckout(int quizId) {
    Integer id = mapper.lockPublication(quizId);
    if (id == null)
      return;
    for (ReviewQuizSource source : mapper.getSources(id))
      if (source.getReviewId() != null)
        mapper.lockApprovedSource(source.getReviewId(), mapper.getCandidate(id).getProductId());
  }

}
