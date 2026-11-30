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
<div id="Catalog" class="AdminReviews">
    <div class="AdminHeading">
        <h2>후기 검수</h2>
    </div>
    <c:if test="${not empty moderationMessage}"><p class="AdminNotice" role="status"><c:out value="${moderationMessage}"/></p></c:if>
    <c:if test="${not empty moderationError}">
        <div class="AdminError" role="alert">후기 #${errorReviewId}: <c:out value="${moderationError}"/>
            <c:if test="${not empty errorReason}"><p>입력한 반려 사유: <c:out value="${errorReason}"/></p></c:if>
        </div>
    </c:if>
    <nav class="AdminTabs" aria-label="검수 상태">
        <c:url var="tabUrl" value="/admin/reviews"><c:param name="status" value="PENDING"/><c:param name="sort" value="${sort}"/><c:param name="query" value="${query}"/></c:url>
        <a href="<c:out value='${tabUrl}'/>" class="${status == 'PENDING' ? 'selected' : ''}">대기 (${pendingCount})</a>
        <c:url var="tabUrl" value="/admin/reviews"><c:param name="status" value="APPROVED"/><c:param name="sort" value="${sort}"/><c:param name="query" value="${query}"/></c:url>
        <a href="<c:out value='${tabUrl}'/>" class="${status == 'APPROVED' ? 'selected' : ''}">통과 (${approvedCount})</a>
        <c:url var="tabUrl" value="/admin/reviews"><c:param name="status" value="REJECTED"/><c:param name="sort" value="${sort}"/><c:param name="query" value="${query}"/></c:url>
        <a href="<c:out value='${tabUrl}'/>" class="${status == 'REJECTED' ? 'selected' : ''}">반려 (${rejectedCount})</a>
    </nav>
    <form method="get" class="AdminSort">
        <input type="hidden" name="status" value="${status}"/>
        <label for="review-query">후기 검색</label>
        <input id="review-query" name="query" maxlength="100" value="<c:out value='${query}'/>" placeholder="상품명 · 작성자 · 후기 내용"/>
        <input type="submit" value="검색"/>
        <c:url var="resetUrl" value="/admin/reviews"><c:param name="status" value="${status}"/><c:param name="sort" value="${sort}"/></c:url>
        <a href="<c:out value='${resetUrl}'/>">초기화</a>
        <label for="review-sort">정렬</label>
        <select id="review-sort" name="sort" onchange="this.form.requestSubmit()">
            <option value="ID_DESC" ${sort == 'ID_DESC' ? 'selected' : ''}>번호 높은 순</option>
            <option value="ID_ASC" ${sort == 'ID_ASC' ? 'selected' : ''}>번호 낮은 순 (기본)</option>
            <option value="DATE_DESC" ${sort == 'DATE_DESC' ? 'selected' : ''}>작성일 최신순</option>
            <option value="DATE_ASC" ${sort == 'DATE_ASC' ? 'selected' : ''}>작성일 오래된 순</option>
            <option value="STAR_DESC" ${sort == 'STAR_DESC' ? 'selected' : ''}>별점 높은 순</option>
            <option value="STAR_ASC" ${sort == 'STAR_ASC' ? 'selected' : ''}>별점 낮은 순</option>
        </select>
        <noscript><input type="submit" value="적용"/></noscript>
    </form>
    <div class="AdminTableWrap">
        <table class="AdminTable">
            <caption>총 ${totalCount}건 중 ${rangeStart}–${rangeEnd}건</caption>
            <colgroup>
                <col style="width:6%"/><col style="width:16%"/><col style="width:9%"/>
                <col style="width:8%"/><col style="width:14%"/><col style="width:8%"/><col style="width:39%"/>
            </colgroup>
            <thead><tr><th scope="col">번호</th><th scope="col">상품</th><th scope="col">작성자</th><th scope="col">별점</th><th scope="col">작성일</th><th scope="col">상태</th><th scope="col">내용 및 검수</th></tr></thead>
            <tbody>
            <c:if test="${empty reviews}"><tr><td colspan="7" class="AdminEmpty"><c:choose><c:when test="${not empty query}">검색 결과가 없습니다. 검색어를 변경하거나 초기화하세요.</c:when><c:when test="${status == 'PENDING'}">검수 대기 중인 후기가 없습니다.</c:when><c:when test="${status == 'APPROVED'}">통과한 후기가 없습니다.</c:when><c:otherwise>반려한 후기가 없습니다.</c:otherwise></c:choose></td></tr></c:if>
            <c:forEach var="review" items="${reviews}">
                <tr>
                    <td>${review.reviewId}</td>
                    <td><c:out value="${review.productName}"/></td>
                    <td><c:out value="${review.userId}"/></td>
                    <td>${review.star} / 5</td>
                    <td><c:out value="${review.createdAt.toLocalDate()}"/></td>
                    <td><span class="AdminStatus ${review.status}"><c:choose><c:when test="${review.status == 'APPROVED'}">통과</c:when><c:when test="${review.status == 'REJECTED'}">반려</c:when><c:otherwise>대기</c:otherwise></c:choose></span></td>
                    <td class="AdminDetailCell">
                        <details ${errorReviewId == review.reviewId ? 'open' : ''}>
                            <summary>내용 확인 및 검수</summary>
                            <p class="AdminReviewContent"><c:out value="${review.content}"/></p>
                            <c:if test="${not empty review.reviewedAt}">
                                <p class="AdminReviewMeta">최종 검수자: <c:out value="${review.reviewedBy}"/> · 최종 검수일: <c:out value="${review.reviewedAt.toLocalDate()}"/> <c:out value="${review.reviewedAt.toLocalTime().withNano(0)}"/></p>
                            </c:if>
                            <c:if test="${errorReviewId == review.reviewId}"><p class="AdminInlineError" role="alert"><c:out value="${moderationError}"/></p></c:if>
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
                        </details>
                    </td>
                </tr>
            </c:forEach>
            </tbody>
        </table>
    </div>
    <nav class="AdminPagination" aria-label="페이지 이동">
        <c:if test="${page > 1}"><c:url var="pageUrl" value="/admin/reviews"><c:param name="status" value="${status}"/><c:param name="sort" value="${sort}"/><c:param name="query" value="${query}"/><c:param name="page" value="${page-1}"/></c:url><a href="<c:out value='${pageUrl}'/>">이전</a></c:if>
        <span>${page} / ${totalPages} 페이지</span>
        <c:if test="${page * 20 < totalCount}"><c:url var="pageUrl" value="/admin/reviews"><c:param name="status" value="${status}"/><c:param name="sort" value="${sort}"/><c:param name="query" value="${query}"/><c:param name="page" value="${page+1}"/></c:url><a href="<c:out value='${pageUrl}'/>">다음</a></c:if>
    </nav>
</div>
<%@ include file="common/IncludeBottom.jsp" %>
