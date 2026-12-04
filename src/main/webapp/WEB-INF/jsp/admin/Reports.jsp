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
<c:url var="periodOrders" value="/admin/orders"><c:param name="from" value="${from}"/><c:param name="to" value="${to}"/></c:url>
<h1><c:out value="${adminTitle}"/></h1><p class="OperationHelp">접수된 주문 기준 금액입니다. 결제 완료·순이익·환불 반영 매출을 의미하지 않습니다. 통화: USD ($).</p>
<c:set var="reportPath" value="/admin/"/>
<c:url var="reportUrl" value="${reportPath}"/>
<form method="get" action="${reportUrl}" class="OperationFilters"><label>시작일 <input type="date" name="from" required value="<c:out value='${from}'/>"/></label><label>종료일 <input type="date" name="to" required value="<c:out value='${to}'/>"/></label><button type="submit" class="OperationPrimary">조회</button>
<c:url var="todayUrl" value="${reportPath}"><c:param name="from" value="${today}"/><c:param name="to" value="${today}"/></c:url><a href="${todayUrl}">오늘</a>
<c:url var="weekUrl" value="${reportPath}"><c:param name="from" value="${weekFrom}"/><c:param name="to" value="${today}"/></c:url><a href="${weekUrl}">최근 7일</a>
<c:url var="monthUrl" value="${reportPath}"><c:param name="from" value="${monthFrom}"/><c:param name="to" value="${today}"/></c:url><a href="${monthUrl}">최근 30일</a></form>
<p class="OperationCount"><c:out value="${from}"/> ~ <c:out value="${to}"/> · 최대 366일</p>
<div class="MetricGrid"><section class="OperationCard"><h2><a href="${periodOrders}">주문 금액 · 주문 확인 →</a></h2><strong>$<fmt:formatNumber value="${totals.amount}" pattern="#,##0.00"/></strong></section><section class="OperationCard"><h2><a href="${periodOrders}">주문 수 · 목록 →</a></h2><strong>${totals.orders}건</strong></section><section class="OperationCard"><h2>판매 수량</h2><strong>${totals.units}개</strong></section><section class="OperationCard"><h2>평균 주문 금액</h2><strong>$<fmt:formatNumber value="${totals.average}" pattern="#,##0.00"/></strong></section></div>
<h2>지금 처리할 업무</h2><p class="OperationHelp">선택 기간과 관계없는 현재 전체 현황입니다. 항목을 누르면 해당 관리 목록으로 이동합니다.</p>
<div class="MetricGrid"><a class="OperationCard MetricLink" href="${pageContext.request.contextPath}/admin/orders?status=P"><span>배송 준비</span><strong>${workload.preparing}건</strong></a><a class="OperationCard MetricLink" href="${pageContext.request.contextPath}/admin/inventory?status=OUT"><span>품절 옵션</span><strong>${workload.outOfStock}개</strong></a><a class="OperationCard MetricLink" href="${pageContext.request.contextPath}/admin/inventory?status=LOW"><span>재고 부족 옵션</span><strong>${workload.lowStock}개</strong></a><a class="OperationCard MetricLink" href="${pageContext.request.contextPath}/admin/reviews"><span>후기 검수 대기</span><strong>${workload.pendingReviews}건</strong></a><a class="OperationCard MetricLink" href="${pageContext.request.contextPath}/admin/quizzes"><span>퀴즈 검수 대기</span><strong>${workload.pendingQuizzes}건</strong></a><a class="OperationCard MetricLink" href="${pageContext.request.contextPath}/admin/products?status=ACTIVE"><span>판매 중인 상품</span><strong>${workload.activeProducts}개</strong></a></div>
<section class="OperationCard"><h2>일별 주문 금액</h2><c:if test="${totals.orders == 0}"><p class="OperationEmpty">선택한 기간에 접수된 주문이 없습니다.</p></c:if>
<c:set var="peak" value="${0}"/><c:forEach var="day" items="${daily}"><c:if test="${day.amount > peak}"><c:set var="peak" value="${day.amount}"/></c:if></c:forEach>
<p class="OperationHelp">표시 기간이 길면 그래프를 좌우로 이동해 확인할 수 있습니다.</p>
<div class="SalesChartWrap"><div class="SalesChart" role="img" aria-label="일별 주문 금액 추이. 정확한 수치는 아래 일별 상세 표에서 확인할 수 있습니다."><c:forEach var="day" items="${daily}"><div class="SalesColumn" title="${day.day}: $${day.amount}"><div class="SalesBar" style="height: ${peak > 0 ? day.amount * 100 / peak : 0}%"></div><span><c:out value="${day.day.substring(5)}"/></span></div></c:forEach></div></div>
<details id="daily-details" ${dailyOpen ? 'open' : ''}><summary>일별 상세 수치 보기</summary>
<p>총 ${dailyCount}일 중 ${dailyStart}–${dailyEnd}일 · 최신 날짜순 · 날짜를 누르면 해당 일의 주문을 확인합니다.</p>
<div class="OperationTableWrap"><table class="OperationTable"><thead><tr><th>날짜</th><th>주문 수</th><th>주문 금액</th></tr></thead><tbody><c:forEach var="day" items="${dailyRows}">
<c:url var="dayOrders" value="/admin/orders"><c:param name="from" value="${day.day}"/><c:param name="to" value="${day.day}"/></c:url>
<tr><td><a href="${dayOrders}"><c:out value="${day.day}"/></a></td><td>${day.orders}</td><td>$<fmt:formatNumber value="${day.amount}" pattern="#,##0.00"/></td></tr></c:forEach></tbody></table></div>
<nav class="OperationPagination" aria-label="일별 상세 페이지">
<c:if test="${dailyPage > 1}"><c:url var="dailyPrev" value="${reportPath}"><c:param name="from" value="${from}"/><c:param name="to" value="${to}"/><c:param name="page" value="${page}"/><c:param name="dailyPage" value="${dailyPage-1}"/><c:param name="dailyOpen" value="true"/></c:url><a href="${dailyPrev}#daily-details">이전</a></c:if>
<span>${dailyPage} / ${dailyPages} 페이지</span>
<c:if test="${dailyPage < dailyPages}"><c:url var="dailyNext" value="${reportPath}"><c:param name="from" value="${from}"/><c:param name="to" value="${to}"/><c:param name="page" value="${page}"/><c:param name="dailyPage" value="${dailyPage+1}"/><c:param name="dailyOpen" value="true"/></c:url><a href="${dailyNext}#daily-details">다음</a></c:if></nav></details></section>
<section class="OperationCard"><h2>상품별 판매 실적</h2><p class="OperationHelp">주문 당시 단가 × 판매 수량 기준입니다. 현재 상품 가격을 바꿔도 과거 판매 금액은 유지됩니다.</p>
<p>총 ${rankingCount}개 상품 중 ${rangeStart}–${rangeEnd}개</p><div class="OperationTableWrap"><table class="OperationTable"><thead><tr><th>순위</th><th>상품</th><th>판매 수량</th><th>주문 수</th><th>상품 주문 금액</th></tr></thead><tbody><c:forEach var="row" items="${ranking}" varStatus="n"><tr><td>${rangeStart+n.index}</td><td><c:url var="productLink" value="/admin/products/${row.productId}"/><a href="${productLink}"><c:out value="${row.name}"/></a><br/><small><c:out value="${row.productId}"/></small><br/><c:url var="productOrders" value="/admin/orders"><c:param name="from" value="${from}"/><c:param name="to" value="${to}"/><c:param name="productId" value="${row.productId}"/></c:url><a href="${productOrders}">해당 상품 주문 보기</a></td><td>${row.units}</td><td>${row.orders}</td><td>$<fmt:formatNumber value="${row.amount}" pattern="#,##0.00"/></td></tr></c:forEach><c:if test="${empty ranking}"><tr><td colspan="5" class="OperationEmpty">선택한 기간에 판매된 상품이 없습니다.</td></tr></c:if></tbody></table></div>
<nav class="OperationPagination" aria-label="상품별 실적 페이지"><c:if test="${page > 1}"><c:url var="prev" value="${reportPath}"><c:param name="from" value="${from}"/><c:param name="to" value="${to}"/><c:param name="page" value="${page-1}"/><c:param name="dailyPage" value="${dailyPage}"/><c:param name="dailyOpen" value="${dailyOpen}"/></c:url><a data-ranking-page href="${prev}">이전</a></c:if><span>${page} / ${totalPages} 페이지</span><c:if test="${page < totalPages}"><c:url var="next" value="${reportPath}"><c:param name="from" value="${from}"/><c:param name="to" value="${to}"/><c:param name="page" value="${page+1}"/><c:param name="dailyPage" value="${dailyPage}"/><c:param name="dailyOpen" value="${dailyOpen}"/></c:url><a data-ranking-page href="${next}">다음</a></c:if></nav></section>
</section><script defer src="${pageContext.request.contextPath}/js/admin-reports.js?v=${applicationScope.assetVersion}"></script><%@ include file="common/IncludeBottom.jsp" %>
