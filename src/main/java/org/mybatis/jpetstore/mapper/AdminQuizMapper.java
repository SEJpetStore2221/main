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

import java.util.List;

import org.apache.ibatis.annotations.Param;
import org.mybatis.jpetstore.domain.Review;
import org.mybatis.jpetstore.domain.ReviewQuizCandidate;
import org.mybatis.jpetstore.domain.ReviewQuizSource;

public interface AdminQuizMapper {
  List<ReviewQuizCandidate> listFiltered(@Param("status") String status, @Param("offset") int offset,
      @Param("sort") String sort, @Param("query") String query);

  int countFiltered(@Param("status") String status, @Param("query") String query);

  ReviewQuizCandidate getCandidate(int candidateId);

  List<ReviewQuizSource> getSources(int candidateId);

  Integer lockCandidate(int candidateId);

  Long getVersion(int candidateId);

  Integer getApproval(int candidateId);

  void save(@Param("candidateId") int candidateId, @Param("approved") int approved, @Param("username") String username,
      @Param("reason") String reason);

  int insertCandidate(ReviewQuizCandidate candidate);

  ReviewQuizCandidate getByRequestId(String requestId);

  org.mybatis.jpetstore.domain.Quiz lockPublishedQuiz(int quizId);

  Integer getLinkedQuizId(int candidateId);

  Integer getLinkedCandidateId(int quizId);

  void linkPublishedQuiz(@Param("candidateId") int candidateId, @Param("quizId") int quizId,
      @Param("version") long version);

  List<Integer> getEligiblePublishedQuizIds(String productId);

  Review lockApprovedSource(@Param("reviewId") int reviewId, @Param("productId") String productId);

  void insertSource(@Param("candidateId") int candidateId, @Param("review") Review review);

  List<ReviewQuizCandidate> getApprovedByProduct(String productId);

  boolean isCurrentApproval(int candidateId);

  Long lockProductContent(String productId);

  void markReviewedContent(int candidateId);

  void publishCandidate(org.mybatis.jpetstore.domain.ReviewQuizCandidate candidate);

  void refreshPublished(org.mybatis.jpetstore.domain.ReviewQuizCandidate candidate);

  void markReviewQuiz(int quizId);

  Integer lockPublication(int quizId);
}
