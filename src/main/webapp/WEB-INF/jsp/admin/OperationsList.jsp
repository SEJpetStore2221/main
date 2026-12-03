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
<h1><c:out value="${adminTitle}"/></h1>
<p class="OperationHelp"><c:choose><c:when test="${isOrders}">주문을 선택해 상품·배송지를 확인하고 배송 상태를 변경하세요.</c:when><c:otherwise>옵션별 재고를 확인하고 입고·실사 결과에 따라 수량을 조정하세요. 부족 기준은 10개 이하입니다.</c:otherwise></c:choose></p>
<c:set var="listPath" value="${isOrders ? '/admin/orders' : '/admin/inventory'}"/>
<c:url var="listUrl" value="${listPath}"/>
<form method="get" action="${listUrl}" class="OperationFilters">
<input type="hidden" name="productId" value="<c:out value='${productId}'/>"/>
<label>검색 <input type="search" name="query" maxlength="100" value="<c:out value='${query}'/>" placeholder="${isOrders ? '주문번호 · 회원 · 수령인' : '상품명 · 상품/옵션 번호'}"/></label>
<label>상태 <select name="status" onchange="this.form.requestSubmit()">
<option value="ALL" ${status == 'ALL' ? 'selected' : ''}>전체</option>
<c:choose><c:when test="${isOrders}"><option value="P" ${status == 'P' ? 'selected' : ''}>배송 준비</option><option value="S" ${status == 'S' ? 'selected' : ''}>배송 중</option><option value="D" ${status == 'D' ? 'selected' : ''}>배송 완료</option></c:when>
<c:otherwise><option value="OUT" ${status == 'OUT' ? 'selected' : ''}>품절 (0개 이하)</option><option value="LOW" ${status == 'LOW' ? 'selected' : ''}>부족 (1~10개)</option><option value="AVAILABLE" ${status == 'AVAILABLE' ? 'selected' : ''}>여유 (11개 이상)</option></c:otherwise></c:choose>
</select></label>
<c:if test="${isOrders}"><label>시작일 <input type="date" name="from" value="<c:out value='${from}'/>"/></label><label>종료일 <input type="date" name="to" value="<c:out value='${to}'/>"/></label></c:if>
<label>정렬 <select name="sort" onchange="this.form.requestSubmit()">
<c:choose><c:when test="${isOrders}"><option value="NEW" ${sort == 'NEW' ? 'selected' : ''}>최신 주문순</option><option value="OLD" ${sort == 'OLD' ? 'selected' : ''}>오래된 주문순</option><option value="AMOUNT" ${sort == 'AMOUNT' ? 'selected' : ''}>금액 높은 순</option></c:when>
<c:otherwise><option value="LOW" ${sort == 'LOW' ? 'selected' : ''}>재고 적은 순</option><option value="HIGH" ${sort == 'HIGH' ? 'selected' : ''}>재고 많은 순</option><option value="NAME" ${sort == 'NAME' ? 'selected' : ''}>상품명순</option></c:otherwise></c:choose>
</select></label><button type="submit" class="OperationPrimary">검색</button><a href="${listUrl}">초기화</a>
</form>
<c:if test="${isOrders}"><div class="OperationNotice"><p>현재 조건의 주문: ${orderSummary.orders}건 · 주문 금액 합계 $<fmt:formatNumber value="${orderSummary.amount}" pattern="#,##0.00"/></p><c:if test="${not empty productId}"><p>상품 필터: <c:out value="${productId}"/> · 합계는 해당 상품이 포함된 주문 전체 금액입니다.</p></c:if></div></c:if>
<p class="OperationCount">총 <c:out value="${totalCount}"/>건 중 ${rangeStart}–${rangeEnd}건</p>
<div class="OperationTableWrap"><table class="OperationTable"><caption class="VisuallyHidden"><c:out value="${adminTitle}"/> 목록</caption>
<thead><tr><c:choose><c:when test="${isOrders}"><th scope="col">주문번호</th><th scope="col">주문자</th><th scope="col">주문일</th><th scope="col">주문 금액</th><th scope="col">배송 상태</th></c:when><c:otherwise><th scope="col">옵션 번호</th><th scope="col">상품 / 옵션</th><th scope="col">가격</th><th scope="col">재고 수량</th><th scope="col">재고 상태</th></c:otherwise></c:choose><th scope="col">관리</th></tr></thead>
<tbody><c:forEach var="row" items="${rows}"><tr>
<c:choose><c:when test="${isOrders}"><td>#${row.orderId}</td><td><c:out value="${row.username}"/></td><td><c:out value="${row.formattedOrderDate}"/></td><td>$<fmt:formatNumber value="${row.totalPrice}" pattern="#,##0.00"/></td><td><span class="OperationBadge"><c:out value="${empty statusLabels[row.status] ? row.status : statusLabels[row.status]}"/></span></td><c:set var="id" value="${row.orderId}"/></c:when>
<c:otherwise><td><c:out value="${row.itemId}"/></td><td><strong><c:out value="${row.productName}"/></strong><br/><small><c:out value="${row.option}"/> · <c:out value="${row.productId}"/></small></td><td>$<fmt:formatNumber value="${row.price}" pattern="#,##0.00"/></td><td><c:out value="${row.qty}"/></td><td><span class="OperationBadge ${row.qty <= 10 ? 'OperationWarning' : ''}">${row.qty <= 0 ? '품절' : (row.qty <= 10 ? '부족' : '여유')}</span></td><c:set var="id" value="${row.itemId}"/></c:otherwise></c:choose>
<c:url var="detailUrl" value="${listPath}/${id}"><c:param name="productId" value="${productId}"/><c:param name="status" value="${status}"/><c:param name="query" value="${query}"/><c:param name="sort" value="${sort}"/><c:param name="from" value="${from}"/><c:param name="to" value="${to}"/><c:param name="page" value="${page}"/></c:url><td><a href="${detailUrl}" class="OperationLink">${isOrders ? '주문 상세' : '수량 조정'}</a></td>
</tr></c:forEach><c:if test="${empty rows}"><tr><td colspan="6" class="OperationEmpty"><c:choose><c:when test="${not empty query or status != 'ALL' or not empty from or not empty to}">조건에 맞는 결과가 없습니다. 검색 조건을 변경하거나 초기화하세요.</c:when><c:otherwise>${isOrders ? '접수된 주문이 없습니다.' : '등록된 재고가 없습니다.'}</c:otherwise></c:choose></td></tr></c:if></tbody></table></div>
<nav class="OperationPagination" aria-label="목록 페이지">
<c:if test="${page > 1}"><c:url var="prev" value="${listPath}"><c:param name="productId" value="${productId}"/><c:param name="status" value="${status}"/><c:param name="query" value="${query}"/><c:param name="sort" value="${sort}"/><c:param name="from" value="${from}"/><c:param name="to" value="${to}"/><c:param name="page" value="${page-1}"/></c:url><a href="${prev}">이전</a></c:if><span>${page} / ${totalPages} 페이지</span>
<c:if test="${page < totalPages}"><c:url var="next" value="${listPath}"><c:param name="productId" value="${productId}"/><c:param name="status" value="${status}"/><c:param name="query" value="${query}"/><c:param name="sort" value="${sort}"/><c:param name="from" value="${from}"/><c:param name="to" value="${to}"/><c:param name="page" value="${page+1}"/></c:url><a href="${next}">다음</a></c:if></nav>
</section><%@ include file="common/IncludeBottom.jsp" %>
