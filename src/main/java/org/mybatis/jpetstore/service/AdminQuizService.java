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

import org.mybatis.jpetstore.domain.ReviewQuizCandidate;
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
    if (!Arrays.asList("PENDING", "APPROVED", "REJECTED").contains(status))
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "잘못된 검수 상태입니다.");
  }

  public void validateSort(String sort) {
    if (!Arrays.asList("ID_DESC", "ID_ASC", "DATE_DESC", "DATE_ASC").contains(sort)) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "잘못된 정렬 기준입니다.");
    }
  }

  public List<ReviewQuizCandidate> list(String username, String status, int page) {
    return list(username, status, page, "ID_ASC");
  }

  public List<ReviewQuizCandidate> list(String username, String status, int page, String sort) {
    return list(username, status, page, sort, "");
  }

  public String normalizeQuery(String query) {
    String value = query == null ? "" : query.trim();
    if (value.length() > 100)
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "검색어는 100자 이내로 입력하세요.");
    return value;
  }

  public List<ReviewQuizCandidate> list(String username, String status, int page, String sort, String query) {
    requireAdmin(username);
    validateStatus(status);
    validateSort(sort);
    if (page < 1 || page > 1000000)
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
    return mapper.listFiltered(status, (page - 1) * 20, sort, normalizeQuery(query));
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
    if (approved != 0 && approved != 1)
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
    String cleaned = reason == null ? "" : reason.trim();
    if (approved == 0 && (cleaned.isEmpty() || cleaned.length() > 500))
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "반려 사유를 1~500자로 입력하세요.");
    if (mapper.lockCandidate(candidateId) == null)
      throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    Long storedVersion = mapper.getVersion(candidateId);
    if (expectedVersion != (storedVersion == null ? 0L : storedVersion)) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "다른 관리자가 처리했거나 검수 결과가 변경되었습니다. 최신 결과를 확인한 뒤 다시 처리하세요.");
    }
    if (Integer.valueOf(approved).equals(mapper.getApproval(candidateId)))
      return false;
    if (approved == 1 && mapper.getSources(candidateId).isEmpty())
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "근거 후기가 없는 후보는 통과시킬 수 없습니다.");
    mapper.save(candidateId, approved, username, approved == 1 ? null : cleaned);
    return true;
  }

  public List<org.mybatis.jpetstore.domain.ReviewQuizSource> getSources(String username, int candidateId) {
    requireAdmin(username);
    return mapper.getSources(candidateId);
  }
}
