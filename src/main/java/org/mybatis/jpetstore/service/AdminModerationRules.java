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

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Shared input rules for review and quiz moderation. {@link #PAGE_SIZE} is the row count of every admin list. */
public final class AdminModerationRules {
  /** Rows on one page of an admin list (the mappers use LIMIT 20). */
  public static final int PAGE_SIZE = 20;

  /** Largest page number an admin list accepts. */
  public static final int MAX_PAGE = 1000000;

  private AdminModerationRules() {
  }

  /**
   * The first row of a list page.
   *
   * @param page
   *          the page number, 1 to {@link #MAX_PAGE}
   *
   * @return the row offset
   */
  public static int offset(int page) {
    if (page < 1 || page > MAX_PAGE)
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
    return (page - 1) * PAGE_SIZE;
  }

  public static void status(String value) {
    if (!Arrays.asList("PENDING", "APPROVED", "REJECTED").contains(value))
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "잘못된 검수 상태입니다.");
  }

  public static void sort(String value, boolean allowStar) {
    if (!Arrays.asList("ID_ASC", "ID_DESC", "DATE_ASC", "DATE_DESC").contains(value)
        && !(allowStar && Arrays.asList("STAR_ASC", "STAR_DESC").contains(value)))
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "잘못된 정렬 기준입니다.");
  }

  public static String query(String value) {
    String normalized = value == null ? "" : value.trim();
    if (normalized.length() > 100)
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "검색어는 100자 이내로 입력하세요.");
    return normalized;
  }

  public static String reason(int approved, String reason) {
    if (approved != 0 && approved != 1)
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
    String normalized = reason == null ? "" : reason.trim();
    if (approved == 0 && (normalized.isEmpty() || normalized.length() > 500))
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "반려 사유를 1~500자로 입력하세요.");
    return approved == 1 ? null : normalized;
  }

  public static void version(Long current, long expected) {
    if (expected != (current == null ? 0L : current))
      throw new ResponseStatusException(HttpStatus.CONFLICT, "다른 관리자가 처리했거나 검수 결과가 변경되었습니다. 최신 결과를 확인한 뒤 다시 처리하세요.");
  }
}
