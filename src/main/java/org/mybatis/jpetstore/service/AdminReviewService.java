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

import java.util.Arrays;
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

  public AdminReviewService(AdminReviewMapper mapper) {
    this.mapper = mapper;
  }

  public void requireAdmin(String username) {
    if (username == null || mapper.countAdmin(username) != 1)
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "관리자만 접근할 수 있습니다.");
  }

  public void validateStatus(String status) {
    if (!Arrays.asList("PENDING", "APPROVED", "REJECTED").contains(status))
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "잘못된 검수 상태입니다.");
  }

  public List<ModeratedReview> list(String username, String status, int page) {
    requireAdmin(username);
    validateStatus(status);
    if (page < 1 || page > 1000000)
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
    return mapper.list(status, (page - 1) * 20);
  }

  public int count(String status) {
    validateStatus(status);
    return mapper.count(status);
  }

  @Transactional
  public void moderate(String username, int reviewId, int approved, String reason) {
    requireAdmin(username);
    if (approved != 0 && approved != 1)
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
    String cleaned = reason == null ? "" : reason.trim();
    if (approved == 0 && (cleaned.isEmpty() || cleaned.length() > 500))
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "반려 사유를 1~500자로 입력하세요.");
    if (mapper.lockReview(reviewId) == null)
      throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    mapper.save(reviewId, approved, username, approved == 1 ? null : cleaned);
  }
}
