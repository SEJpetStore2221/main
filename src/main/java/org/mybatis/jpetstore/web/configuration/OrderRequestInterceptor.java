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
package org.mybatis.jpetstore.web.configuration;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;

import org.mybatis.jpetstore.web.controllers.AccountController;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.HandlerInterceptor;

/** Guards every checkout form submission, including the final confirmation. */
public class OrderRequestInterceptor implements HandlerInterceptor {
  @Override
  public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
    if (!"POST".equals(request.getMethod()))
      return true;
    HttpSession session = request.getSession(false);
    Object account = session == null ? null : session.getAttribute("accountBean");
    if (!(account instanceof AccountController.AccountSession)
        || !((AccountController.AccountSession) account).isAuthenticated()) {
      response.sendRedirect(request.getContextPath() + "/account");
      return false;
    }
    String token = request.getParameter("csrf");
    if (token == null || token.isEmpty() || !token.equals(session.getAttribute("orderCsrf")))
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "주문 화면을 다시 열어 주세요.");
    return true;
  }
}
