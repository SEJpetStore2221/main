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

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;

import org.mybatis.jpetstore.service.AdminAccessService;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice
public class AdminNavigationAdvice {
  private final AdminAccessService service;

  public AdminNavigationAdvice(AdminAccessService service) {
    this.service = service;
  }

  @ModelAttribute
  public void exposeAdminAccess(HttpServletRequest request) {
    request.setAttribute("adminAccess", adminAccess(request));
  }

  public boolean adminAccess(HttpServletRequest request) {
    if (Boolean.TRUE.equals(request.getAttribute("adminAccess")))
      return true;
    HttpSession session = request.getSession(false);
    if (session == null)
      return false;
    Object value = session.getAttribute("accountBean");
    if (!(value instanceof AccountController.AccountSession))
      return false;
    AccountController.AccountSession account = (AccountController.AccountSession) value;
    return account.isAuthenticated() && service.isAdmin(account.getAccount().getUsername());
  }
}
