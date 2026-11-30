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
import java.util.List;
import java.util.TreeSet;

import org.mybatis.jpetstore.domain.Review;
import org.mybatis.jpetstore.domain.ReviewQuizCandidate;
import org.mybatis.jpetstore.mapper.AdminQuizMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Internal handoff for the review-based AI generator; does not generate or publish questions. */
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
    List<Review> sources = new ArrayList<>();
    for (Integer id : new TreeSet<>(sourceReviewIds)) {
      Review review = mapper.lockApprovedSource(id, candidate.getProductId());
      if (review == null)
        throw new IllegalArgumentException("동일 상품의 통과한 후기만 근거로 사용할 수 있습니다.");
      sources.add(review);
    }
    mapper.insertCandidate(candidate);
    for (Review source : sources)
      mapper.insertSource(candidate.getCandidateId(), source);
    return candidate.getCandidateId();
  }

  public List<ReviewQuizCandidate> getApprovedByProduct(String productId) {
    return mapper.getApprovedByProduct(productId);
  }
}
