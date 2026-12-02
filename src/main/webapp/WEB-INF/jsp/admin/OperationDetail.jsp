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
<c:set var="listPath" value="${isOrders ? '/admin/orders' : '/admin/inventory'}"/>
<c:url var="backUrl" value="${listPath}"><c:param name="productId" value="${productId}"/><c:param name="status" value="${status}"/><c:param name="query" value="${query}"/><c:param name="sort" value="${sort}"/><c:param name="from" value="${from}"/><c:param name="to" value="${to}"/><c:param name="page" value="${page}"/></c:url><a href="${backUrl}">← 목록으로</a>
<h1><c:choose><c:when test="${isOrders}">주문 #${order.orderId}</c:when><c:otherwise>재고 조정 · <c:out value="${stock.itemId}"/></c:otherwise></c:choose></h1>
<c:if test="${not empty operationMessage}"><div class="OperationNotice" role="status"><c:out value="${operationMessage}"/></div></c:if>
<c:if test="${not empty operationError}"><div class="OperationError" role="alert"><c:out value="${operationError}"/></div></c:if>
<div class="OperationDetailGrid"><div>
<c:choose><c:when test="${isOrders}">
<section class="OperationCard"><h2>주문 정보</h2><dl><dt>주문자</dt><dd><c:out value="${order.username}"/></dd><dt>주문일</dt><dd><c:out value="${order.formattedOrderDate}"/></dd><dt>주문 금액</dt><dd>$<fmt:formatNumber value="${order.totalPrice}" pattern="#,##0.00"/></dd><dt>배송 상태</dt><dd><c:out value="${empty statusLabels[order.status] ? order.status : statusLabels[order.status]}"/></dd></dl></section>
<section class="OperationCard"><h2>배송지</h2><p><c:out value="${order.shipToFirstName}"/> <c:out value="${order.shipToLastName}"/></p><p><c:out value="${order.shipAddress1}"/> <c:out value="${order.shipAddress2}"/></p><p><c:out value="${order.shipCity}"/>, <c:out value="${order.shipState}"/> <c:out value="${order.shipZip}"/> <c:out value="${order.shipCountry}"/></p></section>
<section class="OperationCard"><h2>주문 상품</h2><div class="OperationTableWrap"><table class="OperationTable"><thead><tr><th>상품 / 옵션</th><th>수량</th><th>단가</th><th>합계</th></tr></thead><tbody><c:forEach var="line" items="${lines}"><tr><td><c:out value="${line.productName}"/><br/><small><c:out value="${line.option}"/> · <c:out value="${line.itemId}"/></small></td><td>${line.quantity}</td><td>$<fmt:formatNumber value="${line.unitPrice}" pattern="#,##0.00"/></td><td>$<fmt:formatNumber value="${line.subtotal}" pattern="#,##0.00"/></td></tr></c:forEach></tbody></table></div></section>
</c:when><c:otherwise>
<section class="OperationCard"><h2><c:out value="${stock.productName}"/></h2><dl><dt>옵션</dt><dd><c:out value="${stock.option}"/></dd><dt>상품 번호</dt><dd><c:out value="${stock.productId}"/></dd><dt>현재 재고</dt><dd><strong>${stock.qty}개</strong></dd><dt>상태</dt><dd>${stock.qty <= 0 ? '품절' : (stock.qty <= 10 ? '부족' : '여유')}</dd></dl></section>
</c:otherwise></c:choose>
</div><section class="OperationCard OperationEdit"><h2>${isOrders ? '배송 상태 변경' : '재고 수량 변경'}</h2>
<c:choose><c:when test="${isOrders and order.status != 'P' and order.status != 'S'}"><p>${order.status == 'D' ? '배송이 완료된 주문입니다.' : '이 주문 상태는 변경할 수 없습니다.'}</p></c:when><c:otherwise>
<c:set var="id" value="${isOrders ? order.orderId : stock.itemId}"/><c:url var="saveUrl" value="${listPath}/${id}"/>
<form method="post" action="${saveUrl}" class="OperationForm" onsubmit="if(this.checkValidity()){this.querySelector('button[type=submit]').disabled=true;}">
<input type="hidden" name="csrf" value="${sessionScope.adminOperationsCsrf}"/>
<input type="hidden" name="productId" value="<c:out value='${productId}'/>"/><input type="hidden" name="status" value="<c:out value='${status}'/>"/><input type="hidden" name="query" value="<c:out value='${query}'/>"/><input type="hidden" name="sort" value="<c:out value='${sort}'/>"/><input type="hidden" name="from" value="<c:out value='${from}'/>"/><input type="hidden" name="to" value="<c:out value='${to}'/>"/><input type="hidden" name="page" value="${page}"/>
<c:choose><c:when test="${isOrders}"><input type="hidden" name="expected" value="<c:out value='${order.status}'/>"/><input type="hidden" name="next" value="${order.status == 'P' ? 'S' : 'D'}"/><p><c:out value="${statusLabels[order.status]}"/> → <strong>${order.status == 'P' ? '배송 중' : '배송 완료'}</strong></p><p class="OperationHelp">실제 발송 또는 수령 완료를 확인한 후 변경하세요.</p></c:when><c:otherwise><input type="hidden" name="version" value="${stock.version}"/><label for="qty">변경 후 총 재고 수량</label><input id="qty" name="qty" type="number" min="0" max="1000000" step="1" required value="<c:out value='${not empty inputQty ? inputQty : stock.qty}'/>"/><p class="OperationHelp">증감량이 아닌 최종 수량을 입력하세요. 0개로 저장하면 품절입니다.</p></c:otherwise></c:choose>
<label for="reason">변경 사유</label><textarea id="reason" name="reason" maxlength="500" rows="4" required placeholder="${isOrders ? '예: 택배 발송 확인' : '예: 신규 입고 / 재고 실사 / 파손'}"><c:out value="${inputReason}"/></textarea><button type="submit" class="OperationPrimary">${isOrders ? '배송 상태 저장' : '재고 수량 저장'}</button>
</form></c:otherwise></c:choose></section></div>
<section class="OperationCard"><h2>변경 이력</h2><p class="OperationHelp">최근 변경 내역 100건을 표시합니다. 재고 이력에는 주문 차감도 포함됩니다.</p>
<div class="OperationTableWrap"><table class="OperationTable"><thead><tr><th>변경일</th><th>처리자</th><th>변경 전 → 변경 후</th><th>사유</th></tr></thead><tbody><c:forEach var="event" items="${history}"><tr><td><c:out value="${event.createdAt}"/></td><td><c:out value="${event.actor}"/></td><td><c:choose><c:when test="${isOrders}"><c:out value="${statusLabels[event.previousStatus]}"/> → <c:out value="${statusLabels[event.nextStatus]}"/></c:when><c:otherwise>${event.previousQty} → ${event.nextQty}</c:otherwise></c:choose></td><td class="OperationReason"><c:out value="${event.reason}"/><c:if test="${not isOrders and event.eventType == 'ORDER'}"><br/><c:url var="eventOrder" value="/admin/orders/${event.orderId}"/><a href="${eventOrder}">주문 #${event.orderId} 확인</a></c:if></td></tr></c:forEach><c:if test="${empty history}"><tr><td colspan="4" class="OperationEmpty">변경 이력이 없습니다.</td></tr></c:if></tbody></table></div></section>
</section><%@ include file="common/IncludeBottom.jsp" %>
