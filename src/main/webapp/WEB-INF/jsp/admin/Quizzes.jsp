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
        <h2>후기 기반 AI 퀴즈 검수</h2>
        <form method="post" action="<c:url value='/admin/quizzes/generate'/>" class="AdminActions"
              onsubmit="this.querySelector('button').disabled = true;">
            <input type="hidden" name="csrf" value="<c:out value='${sessionScope.adminQuizCsrf}'/>"/>
            <button type="submit">후기로 AI 퀴즈 만들기</button>
        </form>
    </div>
    <c:if test="${not empty moderationMessage}"><p class="AdminNotice" role="status"><c:out value="${moderationMessage}"/></p></c:if>
    <c:if test="${not empty moderationError}">
        <div class="AdminError" role="alert">퀴즈 #${errorCandidateId}: <c:out value="${moderationError}"/>
            <c:if test="${not empty errorReason}"><p>입력한 반려 사유: <c:out value="${errorReason}"/></p></c:if>
        </div>
    </c:if>
    <nav class="AdminTabs" aria-label="검수 상태">
        <c:url var="tabUrl" value="/admin/quizzes"><c:param name="status" value="PENDING"/><c:param name="sort" value="${sort}"/><c:param name="query" value="${query}"/></c:url>
        <a href="<c:out value='${tabUrl}'/>" class="${status == 'PENDING' ? 'selected' : ''}">대기 (${pendingCount})</a>
        <c:url var="tabUrl" value="/admin/quizzes"><c:param name="status" value="APPROVED"/><c:param name="sort" value="${sort}"/><c:param name="query" value="${query}"/></c:url>
        <a href="<c:out value='${tabUrl}'/>" class="${status == 'APPROVED' ? 'selected' : ''}">통과 (${approvedCount})</a>
        <c:url var="tabUrl" value="/admin/quizzes"><c:param name="status" value="REJECTED"/><c:param name="sort" value="${sort}"/><c:param name="query" value="${query}"/></c:url>
        <a href="<c:out value='${tabUrl}'/>" class="${status == 'REJECTED' ? 'selected' : ''}">반려 (${rejectedCount})</a>
    </nav>
    <form method="get" class="AdminSort">
        <input type="hidden" name="status" value="${status}"/>
        <label for="review-query">퀴즈 검색</label>
        <input id="review-query" name="query" maxlength="100" value="<c:out value='${query}'/>" placeholder="상품명 · 문제 내용"/>
        <input type="submit" value="검색"/>
        <c:url var="resetUrl" value="/admin/quizzes"><c:param name="status" value="${status}"/><c:param name="sort" value="${sort}"/></c:url>
        <a href="<c:out value='${resetUrl}'/>">초기화</a>
        <label for="review-sort">정렬</label>
        <select id="review-sort" name="sort" onchange="this.form.requestSubmit()">
            <option value="ID_DESC" ${sort == 'ID_DESC' ? 'selected' : ''}>번호 높은 순</option>
            <option value="ID_ASC" ${sort == 'ID_ASC' ? 'selected' : ''}>번호 낮은 순 (기본)</option>
            <option value="DATE_DESC" ${sort == 'DATE_DESC' ? 'selected' : ''}>생성일 최신순</option>
            <option value="DATE_ASC" ${sort == 'DATE_ASC' ? 'selected' : ''}>생성일 오래된 순</option>
        </select>
        <noscript><input type="submit" value="적용"/></noscript>
    </form>
    <div class="AdminTableWrap">
        <table class="AdminTable">
            <caption>총 ${totalCount}건 중 ${rangeStart}–${rangeEnd}건</caption>
            <colgroup><col style="width:8%"/><col style="width:22%"/><col style="width:32%"/><col style="width:14%"/><col style="width:24%"/></colgroup>
            <thead><tr><th scope="col">번호</th><th scope="col">상품</th><th scope="col">문제</th><th scope="col">상태</th><th scope="col">검수</th></tr></thead>
            <tbody>
            <c:if test="${empty quizzes}"><tr><td colspan="5" class="AdminEmpty"><c:choose><c:when test="${not empty query}">검색 결과가 없습니다. 검색어를 변경하거나 초기화하세요.</c:when><c:when test="${status == 'PENDING'}">검수 대기 중인 퀴즈가 없습니다.</c:when><c:when test="${status == 'APPROVED'}">통과한 퀴즈가 없습니다.</c:when><c:otherwise>반려한 퀴즈가 없습니다.</c:otherwise></c:choose></td></tr></c:if>
            <c:forEach var="quiz" items="${quizzes}">
                <tr>
                    <td>${quiz.candidateId}</td>
                    <td><c:out value="${quiz.productName}"/></td>
                    <td><span class="AdminQuizQuestion"><c:out value="${quiz.question}"/></span></td>
                    <td><span class="AdminStatus ${quiz.status}"><c:choose><c:when test="${quiz.status == 'APPROVED'}">통과</c:when><c:when test="${quiz.status == 'REJECTED'}">반려</c:when><c:otherwise>대기</c:otherwise></c:choose></span></td>
                    <td>
                        <c:url var="detailUrl" value="/admin/quizzes/${quiz.candidateId}"><c:param name="status" value="${status}"/><c:param name="sort" value="${sort}"/><c:param name="query" value="${query}"/><c:param name="page" value="${page}"/></c:url>
                        <a class="Button AdminReviewLink" href="<c:out value='${detailUrl}'/>">검수</a>
                    </td>
                </tr>
            </c:forEach>
            </tbody>
        </table>
    </div>
    <nav class="AdminPagination" aria-label="페이지 이동">
        <c:if test="${page > 1}"><c:url var="pageUrl" value="/admin/quizzes"><c:param name="status" value="${status}"/><c:param name="sort" value="${sort}"/><c:param name="query" value="${query}"/><c:param name="page" value="${page-1}"/></c:url><a href="<c:out value='${pageUrl}'/>">이전</a></c:if>
        <span>${page} / ${totalPages} 페이지</span>
        <c:if test="${page * 20 < totalCount}"><c:url var="pageUrl" value="/admin/quizzes"><c:param name="status" value="${status}"/><c:param name="sort" value="${sort}"/><c:param name="query" value="${query}"/><c:param name="page" value="${page+1}"/></c:url><a href="<c:out value='${pageUrl}'/>">다음</a></c:if>
    </nav>
</div>
<%@ include file="common/IncludeBottom.jsp" %>
