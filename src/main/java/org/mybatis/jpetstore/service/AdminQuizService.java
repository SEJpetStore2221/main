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

import java.util.List;
import java.util.Objects;

import org.mybatis.jpetstore.domain.Review;
import org.mybatis.jpetstore.domain.ReviewQuizCandidate;
import org.mybatis.jpetstore.domain.ReviewQuizSource;
import org.mybatis.jpetstore.mapper.AdminQuizMapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AdminQuizService {
  private final AdminQuizMapper mapper;
  private final AdminAccessService access;

  public AdminQuizService(AdminQuizMapper mapper, AdminAccessService access) {
    this.mapper = mapper;
    this.access = access;
  }

  public void requireAdmin(String username) {
    access.requireAdmin(username);
  }

  public void validateStatus(String status) {
    AdminModerationRules.status(status);
  }

  public void validateSort(String sort) {
    AdminModerationRules.sort(sort, false);
  }

  public List<ReviewQuizCandidate> list(String username, String status, int page) {
    return list(username, status, page, "ID_ASC");
  }

  public List<ReviewQuizCandidate> list(String username, String status, int page, String sort) {
    return list(username, status, page, sort, "");
  }

  public String normalizeQuery(String query) {
    return AdminModerationRules.query(query);
  }

  public List<ReviewQuizCandidate> list(String username, String status, int page, String sort, String query) {
    requireAdmin(username);
    validateStatus(status);
    validateSort(sort);
    return mapper.listFiltered(status, AdminModerationRules.offset(page), sort, normalizeQuery(query));
  }

  public ReviewQuizCandidate getCandidate(String username, int candidateId) {
    requireAdmin(username);
    ReviewQuizCandidate candidate = mapper.getCandidate(candidateId);
    if (candidate == null)
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "삭제되었거나 존재하지 않는 퀴즈입니다.");
    return candidate;
  }

  public int count(String status) {
    return count(status, "");
  }

  public int count(String status, String query) {
    validateStatus(status);
    return mapper.countFiltered(status, normalizeQuery(query));
  }

  @Transactional
  public boolean moderate(String username, int candidateId, int approved, String reason, long expectedVersion) {
    requireAdmin(username);
    String cleaned = AdminModerationRules.reason(approved, reason);
    ReviewQuizCandidate initial = mapper.getCandidate(candidateId);
    if (initial == null)
      throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    // All purchase/publication paths lock product before candidate.
    mapper.lockProductContent(initial.getProductId());
    if (mapper.lockCandidate(candidateId) == null)
      throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    Long storedVersion = mapper.getVersion(candidateId);
    AdminModerationRules.version(storedVersion, expectedVersion);
    ReviewQuizCandidate candidate = mapper.getCandidate(candidateId);

    if (Integer.valueOf(approved).equals(mapper.getApproval(candidateId))
        && !(approved == 1 && candidate.isProductChanged()))
      return false;
    if (approved == 1) {
      lockCurrentSources(candidate);
      mapper.markReviewedContent(candidateId);
    }
    mapper.save(candidateId, approved, username, approved == 1 ? null : cleaned);
    return true;
  }

  /** Checks every source review is still approved and unchanged, and locks them until the approval is saved. */
  private void lockCurrentSources(ReviewQuizCandidate candidate) {
    List<ReviewQuizSource> sources = mapper.getSources(candidate.getCandidateId());
    if (sources.isEmpty())
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "근거 후기가 없는 후보는 통과시킬 수 없습니다.");
    if (sources.stream().anyMatch(source -> !"APPROVED".equals(source.getSourceStatus())))
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "근거 후기가 삭제·변경·반려되었습니다. 현재 승인된 후기로 새 후보를 생성하세요.");
    for (ReviewQuizSource source : sources) {
      Review current = mapper.lockApprovedSource(source.getReviewId(), candidate.getProductId());
      if (current == null || !Objects.equals(current.getContent(), source.getSourceContent()))
        throw new ResponseStatusException(HttpStatus.CONFLICT, "검수 도중 근거 후기가 변경되었습니다.");
    }
  }

  public List<ReviewQuizSource> getSources(String username, int candidateId) {
    requireAdmin(username);
    return mapper.getSources(candidateId);
  }
}
