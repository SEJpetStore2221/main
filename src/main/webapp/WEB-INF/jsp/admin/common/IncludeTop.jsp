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
<!DOCTYPE html>
<html lang="ko">
<head>
    <meta charset="UTF-8"/>
    <meta name="viewport" content="width=device-width, initial-scale=1"/>
    <title><c:out value="${adminTitle}"/> · JPetStore 관리자</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/jpetstore.css?v=${applicationScope.assetVersion}"/>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/admin.css?v=${applicationScope.assetVersion}"/>
    <c:if test="${not empty adminStylesheet}"><link rel="stylesheet" href="${pageContext.request.contextPath}/css/<c:out value='${adminStylesheet}'/>?v=${applicationScope.assetVersion}"/></c:if>
</head>
<body class="AdminLayout">
    <header class="AdminHeader">
        <a href="${pageContext.request.contextPath}/admin/"><img src="${pageContext.request.contextPath}/images/logo-topbar.gif" alt="JPetStore 관리자"/></a>
        <strong>관리자</strong>
        <div class="AdminHeaderActions">
            <a href="${pageContext.request.contextPath}/catalog">상품 화면으로</a>
            <a href="${pageContext.request.contextPath}/account/signoff">로그아웃</a>
        </div>
    </header>
    <nav class="AdminNavigation" aria-label="관리자 메뉴">
        <a href="${pageContext.request.contextPath}/admin/" class="${adminSection == 'dashboard' ? 'selected' : ''}" ${adminSection == 'dashboard' ? 'aria-current="page"' : ''}>대시보드</a>
        <a href="${pageContext.request.contextPath}/admin/orders" class="${adminSection == 'orders' ? 'selected' : ''}" ${adminSection == 'orders' ? 'aria-current="page"' : ''}>주문 관리</a>
        <a href="${pageContext.request.contextPath}/admin/products" class="${adminSection == 'products' ? 'selected' : ''}" ${adminSection == 'products' ? 'aria-current="page"' : ''}>상품 관리</a>
        <a href="${pageContext.request.contextPath}/admin/inventory" class="${adminSection == 'inventory' ? 'selected' : ''}" ${adminSection == 'inventory' ? 'aria-current="page"' : ''}>재고 관리</a>
        <a href="${pageContext.request.contextPath}/admin/sales" class="${adminSection == 'sales' ? 'selected' : ''}" ${adminSection == 'sales' ? 'aria-current="page"' : ''}>주문 실적 통계</a>
        <a href="${pageContext.request.contextPath}/admin/reviews" class="${adminSection == 'reviews' ? 'selected' : ''}" ${adminSection == 'reviews' ? 'aria-current="page"' : ''}>후기 검수</a>
        <a href="${pageContext.request.contextPath}/admin/quizzes" class="${adminSection == 'quizzes' ? 'selected' : ''}" ${adminSection == 'quizzes' ? 'aria-current="page"' : ''}>AI 후기 퀴즈 검수</a>
    </nav>
    <main id="Content">
