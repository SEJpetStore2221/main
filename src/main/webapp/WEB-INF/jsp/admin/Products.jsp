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
<%@ taglib uri="http://java.sun.com/jsp/jstl/fmt" prefix="fmt" %>
<%@ include file="common/IncludeTop.jsp" %>
<section class="AdminOperations">
<div class="CatalogHeading"><h1>상품 관리</h1><a class="OperationPrimary CatalogButton" href="${pageContext.request.contextPath}/admin/products/new">상품 등록</a></div>
<p class="OperationHelp">상품 정보와 옵션 가격을 관리합니다. 판매 중지해도 기존 주문·후기·퀴즈 기록은 유지됩니다.</p>
<form method="get" class="OperationFilters" action="${pageContext.request.contextPath}/admin/products">
<label>검색 <input type="search" name="query" maxlength="100" value="<c:out value='${query}'/>" placeholder="상품명 · 상품 번호"/></label>
<label>판매 상태 <select name="status" onchange="this.form.requestSubmit()"><option value="ALL" ${status == 'ALL' ? 'selected' : ''}>전체</option><option value="ACTIVE" ${status == 'ACTIVE' ? 'selected' : ''}>판매 중</option><option value="ARCHIVED" ${status == 'ARCHIVED' ? 'selected' : ''}>판매 중지</option></select></label>
<label>카테고리 <select name="category" onchange="this.form.requestSubmit()"><option value="">전체</option><c:forEach var="cat" items="${categories}"><option value="<c:out value='${cat.id}'/>" ${category == cat.id ? 'selected' : ''}><c:out value="${cat.name}"/></option></c:forEach></select></label>
<label>정렬 <select name="sort" onchange="this.form.requestSubmit()"><option value="NAME" ${sort == 'NAME' ? 'selected' : ''}>상품명순</option><option value="ID" ${sort == 'ID' ? 'selected' : ''}>상품 번호순</option></select></label><button class="OperationPrimary" type="submit">검색</button><a href="${pageContext.request.contextPath}/admin/products">초기화</a></form>
<p class="OperationCount">총 ${totalCount}건 중 ${rangeStart}–${rangeEnd}건</p>
<div class="OperationTableWrap"><table class="OperationTable"><thead><tr><th>상품 번호</th><th>상품명</th><th>카테고리</th><th>가격</th><th>옵션 수</th><th>판매 상태</th><th>관리</th></tr></thead><tbody>
<c:forEach var="p" items="${products}"><tr><td><c:out value="${p.productId}"/></td><td><c:out value="${p.name}"/></td><td><c:out value="${p.category}"/></td><td><c:choose><c:when test="${not empty p.minPrice}">$<fmt:formatNumber value="${p.minPrice}" pattern="#,##0.00"/>부터</c:when><c:otherwise>옵션 없음</c:otherwise></c:choose></td><td>${p.optionCount}</td><td><span class="OperationBadge ${not p.active ? 'OperationWarning' : ''}">${p.active ? '판매 중' : '판매 중지'}</span></td>
<c:url var="edit" value="/admin/products/${p.productId}"><c:param name="status" value="${status}"/><c:param name="query" value="${query}"/><c:param name="sort" value="${sort}"/><c:param name="category" value="${category}"/><c:param name="page" value="${page}"/></c:url><td><a href="${edit}">상세·수정</a></td></tr></c:forEach>
<c:if test="${empty products}"><tr><td colspan="7" class="OperationEmpty">${not empty query or status != 'ALL' or not empty category ? '조건에 맞는 상품이 없습니다.' : '등록된 상품이 없습니다.'}</td></tr></c:if></tbody></table></div>
<nav class="OperationPagination" aria-label="상품 목록 페이지"><c:if test="${page > 1}"><c:url var="prev" value="/admin/products"><c:param name="status" value="${status}"/><c:param name="query" value="${query}"/><c:param name="sort" value="${sort}"/><c:param name="category" value="${category}"/><c:param name="page" value="${page-1}"/></c:url><a href="${prev}">이전</a></c:if><span>${page} / ${totalPages} 페이지</span><c:if test="${page < totalPages}"><c:url var="next" value="/admin/products"><c:param name="status" value="${status}"/><c:param name="query" value="${query}"/><c:param name="sort" value="${sort}"/><c:param name="category" value="${category}"/><c:param name="page" value="${page+1}"/></c:url><a href="${next}">다음</a></c:if></nav>
</section><%@ include file="common/IncludeBottom.jsp" %>
