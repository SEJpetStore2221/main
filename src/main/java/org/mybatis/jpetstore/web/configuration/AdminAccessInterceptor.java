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

import org.mybatis.jpetstore.service.AdminAccessService;
import org.mybatis.jpetstore.web.controllers.AccountController;
import org.springframework.web.servlet.HandlerInterceptor;

/** Common guard for every admin route, including future quiz pages. */
public class AdminAccessInterceptor implements HandlerInterceptor {
  private final AdminAccessService access;

  public AdminAccessInterceptor(AdminAccessService access) {
    this.access = access;
  }

  @Override
  public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
    HttpSession session = request.getSession(false);
    Object value = session == null ? null : session.getAttribute("accountBean");
    if (!(value instanceof AccountController.AccountSession)
        || !((AccountController.AccountSession) value).isAuthenticated()) {
      response.sendRedirect(request.getContextPath() + "/account/admin");
      return false;
    }
    String username = ((AccountController.AccountSession) value).getAccount().getUsername();
    access.requireAdmin(username);
    request.setAttribute("adminAccess", true);
    return true;
  }
}
