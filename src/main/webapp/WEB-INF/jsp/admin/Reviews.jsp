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
<%@ include file="../common/IncludeTop.jsp" %>
<div id="Catalog" style="max-width:1000px;margin:auto;text-align:left">
<h2>후기 검수</h2>
<p>후기는 검수 결과와 관계없이 노출됩니다. 통과한 후기만 AI 사용 대상입니다.</p>
<nav>
 <a href="?status=PENDING">대기 (${pendingCount})</a> |
 <a href="?status=APPROVED">통과 (${approvedCount})</a> |
 <a href="?status=REJECTED">반려 (${rejectedCount})</a>
</nav>
<c:if test="${empty reviews}"><p>해당 상태의 후기가 없습니다.</p></c:if>
<c:forEach var="review" items="${reviews}">
<article style="border:1px solid #ccc;padding:16px;margin:16px 0">
<h3><c:out value="${review.productName}"/> · 후기 #${review.reviewId}</h3>
<p>작성자: <c:out value="${review.userId}"/> · 별점: ${review.star} · 작성: <c:out value="${review.createdAt}"/></p>
<p style="white-space:pre-wrap;overflow-wrap:anywhere"><c:out value="${review.content}"/></p>
<c:if test="${not empty review.reviewedAt}">
<p>검수자: <c:out value="${review.reviewedBy}"/> · 시각: <c:out value="${review.reviewedAt}"/></p>
<p>반려 사유: <c:out value="${review.rejectionReason}"/></p>
</c:if>
<form method="post" action="${pageContext.request.contextPath}/admin/reviews/${review.reviewId}">
<input type="hidden" name="csrf" value="${sessionScope.adminReviewCsrf}"/>
<input type="hidden" name="status" value="${status}"/>
<button type="submit" name="approved" value="1">통과</button>
</form>
<form method="post" action="${pageContext.request.contextPath}/admin/reviews/${review.reviewId}">
<input type="hidden" name="csrf" value="${sessionScope.adminReviewCsrf}"/>
<input type="hidden" name="status" value="${status}"/>
<label>반려 사유 <input name="reason" maxlength="500" required value="<c:out value='${review.rejectionReason}'/>"/></label>
<button type="submit" name="approved" value="0">반려</button>
</form>
</article>
</c:forEach>
<p>${page} 페이지</p>
<c:if test="${page > 1}"><a href="?status=${status}&amp;page=${page-1}">이전</a></c:if>
<c:if test="${page * 20 < totalCount}"><a href="?status=${status}&amp;page=${page+1}">다음</a></c:if>
</div>
<%@ include file="../common/IncludeBottom.jsp" %>
