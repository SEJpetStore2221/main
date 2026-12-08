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
package org.mybatis.jpetstore.web.controllers;

import java.util.Map;
import java.util.UUID;

import javax.servlet.http.HttpSession;

import org.mybatis.jpetstore.service.AdminModerationRules;
import org.springframework.http.HttpStatus;
import org.springframework.ui.Model;
import org.springframework.web.server.ResponseStatusException;

/** Shared page context; each feature retains its own endpoints and CSRF token. */
public final class AdminPageSupport {
  private AdminPageSupport() {
  }

  public static void requirePage(int page) {
    if (page < 1)
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
  }

  /**
   * Reads a page number parameter (1 when missing).
   *
   * @throws ResponseStatusException
   *           BAD_REQUEST if it is not a number between 1 and {@link AdminModerationRules#MAX_PAGE}
   */
  public static int pageNumber(Map<String, String> params, String key) {
    try {
      int page = Integer.parseInt(params.getOrDefault(key, "1"));
      if (page >= 1 && page <= AdminModerationRules.MAX_PAGE) {
        return page;
      }
    } catch (NumberFormatException e) {
      // reported below
    }
    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "페이지를 확인하세요.");
  }

  public static int paginate(Model model, int page, int total) {
    requirePage(page);
    int size = AdminModerationRules.PAGE_SIZE;
    int pages = total == 0 ? 1 : (total - 1) / size + 1;
    int current = Math.min(page, pages);
    model.addAttribute("totalPages", pages);
    model.addAttribute("rangeStart", total == 0 ? 0 : (current - 1) * size + 1);
    model.addAttribute("rangeEnd", (int) Math.min((long) current * size, total));
    return current;
  }

  public static void csrf(HttpSession session, String key) {
    if (session.getAttribute(key) == null)
      session.setAttribute(key, UUID.randomUUID().toString());
  }
}
