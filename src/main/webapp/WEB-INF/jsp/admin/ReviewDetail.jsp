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
<%@ page pageEncoding="UTF-8" %>
<%@ include file="common/IncludeTop.jsp" %>
<div id="Catalog" class="AdminReviews AdminReviewDetail">
    <c:url var="backUrl" value="/admin/reviews"><c:param name="status" value="${status}"/><c:param name="sort" value="${sort}"/><c:param name="query" value="${query}"/><c:param name="page" value="${page}"/></c:url>
    <a href="<c:out value='${backUrl}'/>">← 목록으로</a>
    <h2>후기 #${review.reviewId} 검수</h2>
    <c:if test="${not empty moderationError}"><p class="AdminError" role="alert"><c:out value="${moderationError}"/></p></c:if>
    <dl class="AdminReviewInfo">
        <dt>상품</dt><dd><c:out value="${review.productName}"/></dd>
        <dt>작성자</dt><dd><c:out value="${review.userId}"/></dd>
        <dt>별점</dt><dd>${review.star} / 5</dd>
        <dt>작성일</dt><dd><c:out value="${review.createdAt.toLocalDate()}"/> <c:out value="${review.createdAt.toLocalTime().withNano(0)}"/></dd>
        <dt>검수 상태</dt><dd><c:choose><c:when test="${review.status == 'APPROVED'}">통과</c:when><c:when test="${review.status == 'REJECTED'}">반려</c:when><c:otherwise>대기</c:otherwise></c:choose></dd>
        <c:if test="${not empty review.reviewedAt}">
            <dt>최종 검수자</dt><dd><c:out value="${review.reviewedBy}"/></dd>
            <dt>최종 검수일</dt><dd><c:out value="${review.reviewedAt.toLocalDate()}"/> <c:out value="${review.reviewedAt.toLocalTime().withNano(0)}"/></dd>
        </c:if>
    </dl>
    <section class="AdminReviewBody"><h3>후기 내용</h3><p class="AdminReviewContent"><c:out value="${review.content}"/></p></section>
                            <form method="post" class="AdminReviewForm" action="${pageContext.request.contextPath}/admin/reviews/${review.reviewId}">
                                <input type="hidden" name="page" value="${page}"/>
                                <input type="hidden" name="version" value="${review.version}"/>
                                <input type="hidden" name="csrf" value="${sessionScope.adminReviewCsrf}"/>
                                <input type="hidden" name="status" value="${status}"/>
                                <input type="hidden" name="sort" value="${sort}"/>
                                <input type="hidden" name="query" value="<c:out value='${query}'/>"/>
                                <label for="reason-${review.reviewId}">반려 사유</label>
                                <textarea id="reason-${review.reviewId}" name="reason" maxlength="500" rows="3" required placeholder="반려 시 사유를 입력하세요"><c:out value="${errorReviewId == review.reviewId ? errorReason : review.rejectionReason}"/></textarea>
                                <div class="AdminActions">
                                    <button type="submit" name="approved" value="1" formnovalidate class="AdminApprove" ${review.status == 'APPROVED' ? 'disabled' : ''}>통과</button>
                                    <button type="submit" name="approved" value="0" class="AdminReject" ${review.status == 'REJECTED' ? 'disabled' : ''}>반려</button>
                                </div>
                            </form>
</div>
<%@ include file="common/IncludeBottom.jsp" %>
