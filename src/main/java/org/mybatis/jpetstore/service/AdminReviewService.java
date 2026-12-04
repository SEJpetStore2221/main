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

import org.mybatis.jpetstore.domain.ModeratedReview;
import org.mybatis.jpetstore.mapper.AdminReviewMapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AdminReviewService {
  private final AdminReviewMapper mapper;
  private final AdminAccessService access;

  public AdminReviewService(AdminReviewMapper mapper, AdminAccessService access) {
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
    AdminModerationRules.sort(sort, true);
  }

  public List<ModeratedReview> list(String username, String status, int page) {
    return list(username, status, page, "ID_ASC");
  }

  public List<ModeratedReview> list(String username, String status, int page, String sort) {
    return list(username, status, page, sort, "");
  }

  public String normalizeQuery(String query) {
    return AdminModerationRules.query(query);
  }

  public List<ModeratedReview> list(String username, String status, int page, String sort, String query) {
    requireAdmin(username);
    validateStatus(status);
    validateSort(sort);
    if (page < 1 || page > 1000000)
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
    return mapper.listFiltered(status, (page - 1) * 20, sort, normalizeQuery(query));
  }

  public ModeratedReview getReview(String username, int reviewId) {
    requireAdmin(username);
    ModeratedReview review = mapper.getReview(reviewId);
    if (review == null)
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "삭제되었거나 존재하지 않는 후기입니다.");
    return review;
  }

  public int count(String status) {
    return count(status, "");
  }

  public int count(String status, String query) {
    validateStatus(status);
    return mapper.countFiltered(status, normalizeQuery(query));
  }

  @Transactional
  public boolean moderate(String username, int reviewId, int approved, String reason, long expectedVersion) {
    requireAdmin(username);
    String cleaned = AdminModerationRules.reason(approved, reason);
    if (mapper.lockReview(reviewId) == null)
      throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    Long storedVersion = mapper.getVersion(reviewId);
    AdminModerationRules.version(storedVersion, expectedVersion);
    if (Integer.valueOf(approved).equals(mapper.getApproval(reviewId)))
      return false;
    mapper.save(reviewId, approved, username, approved == 1 ? null : cleaned);
    return true;
  }
}
