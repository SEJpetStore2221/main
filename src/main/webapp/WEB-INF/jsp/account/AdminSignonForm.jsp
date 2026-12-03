<%--

       Copyright 2010-2026 the original author or authors.

       Licensed under the Apache License, Version 2.0 (the "License");
       you may not use this file except in compliance with the License.
       You may obtain a copy of the License at

          https://www.apache.org/licenses/LICENSE-2.0

       Unless required by applicable law or agreed to in writing, software
       distributed under the License is distributed on an "AS IS" BASIS,
       WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
       See the License for the specific language governing permissions and
       limitations under the License.

--%>
<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib uri="http://java.sun.com/jsp/jstl/core" prefix="c" %>
<!DOCTYPE html><html lang="ko"><head><meta charset="UTF-8"/><meta name="viewport" content="width=device-width, initial-scale=1"/>
<title>관리자 로그인 · JPetStore</title>
<link rel="stylesheet" href="${pageContext.request.contextPath}/css/jpetstore.css"/>
<link rel="stylesheet" href="${pageContext.request.contextPath}/css/admin.css"/>
<link rel="stylesheet" href="${pageContext.request.contextPath}/css/admin-operations.css"/>
<style>.AdminLogin {max-width:420px;margin:48px auto;padding:24px}.AdminLogin label{display:block;margin:16px 0}.AdminLogin input{display:block;box-sizing:border-box;width:100%;padding:10px;margin-top:6px}.AdminLogin button{width:100%;padding:12px}.AdminLogin p{line-height:1.6}</style>
</head><body class="AdminLayout">
<header class="AdminHeader"><a href="${pageContext.request.contextPath}/catalog"><img src="${pageContext.request.contextPath}/images/logo-topbar.gif" alt="JPetStore 상품 홈"/></a><strong>관리자</strong></header>
<main id="Content"><section class="AdminLogin"><h1>관리자 로그인</h1><p>관리자 계정으로 로그인해 주세요.</p>
<c:if test="${not empty message}"><p role="alert"><c:out value="${message}"/></p></c:if>
<form method="post" action="${pageContext.request.contextPath}/account/admin/signon">
<label for="adminUsername">아이디<input id="adminUsername" name="username" autocomplete="username" required autofocus/></label>
<label for="adminPassword">비밀번호<input id="adminPassword" name="password" type="password" autocomplete="current-password" required/></label>
<button class="OperationPrimary" type="submit">관리자 로그인</button></form>
<p><a href="${pageContext.request.contextPath}/account">일반 사용자 로그인</a> · <a href="${pageContext.request.contextPath}/catalog">상품 홈</a></p>
</section></main></body></html>
