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
    <c:url var="backUrl" value="/admin/quizzes"><c:param name="status" value="${status}"/><c:param name="sort" value="${sort}"/><c:param name="query" value="${query}"/><c:param name="page" value="${page}"/></c:url>
    <a href="<c:out value='${backUrl}'/>">← 목록으로</a>
    <h2>후기 기반 AI 퀴즈 #${quiz.candidateId} 검수</h2>
    <c:if test="${not empty moderationError}"><p class="AdminError" role="alert"><c:out value="${moderationError}"/></p></c:if>
    <dl class="AdminReviewInfo">
        <dt>상품</dt><dd><c:out value="${quiz.productName}"/></dd>
        <dt>생성일</dt><dd><c:out value="${quiz.createdAt.toLocalDate()}"/> <c:out value="${quiz.createdAt.toLocalTime().withNano(0)}"/></dd>
        <dt>검수 상태</dt><dd><c:choose><c:when test="${quiz.status == 'APPROVED'}">통과</c:when><c:when test="${quiz.status == 'REJECTED'}">반려</c:when><c:otherwise>대기</c:otherwise></c:choose></dd>
        <c:if test="${not empty quiz.reviewedAt}">
            <dt>최종 검수자</dt><dd><c:out value="${quiz.reviewedBy}"/></dd>
            <dt>최종 검수일</dt><dd><c:out value="${quiz.reviewedAt.toLocalDate()}"/> <c:out value="${quiz.reviewedAt.toLocalTime().withNano(0)}"/></dd>
        </c:if>
    </dl>
    <section class="AdminReviewBody">
        <h3>문제</h3><p class="AdminReviewContent"><c:out value="${quiz.question}"/></p>
        <ol class="AdminQuizChoices"><c:forEach var="choice" items="${quiz.choices}" varStatus="item"><li class="${item.count == quiz.answer ? 'correct' : ''}"><c:out value="${choice}"/><c:if test="${item.count == quiz.answer}"> <strong>(정답)</strong></c:if></li></c:forEach></ol>
        <h3>해설</h3><p class="AdminReviewContent"><c:out value="${quiz.explanation}"/></p>
    </section>
    <section class="AdminReviewBody"><h3>생성에 사용한 근거 후기 (${sources.size()}건)</h3>
        <c:if test="${empty sources}"><p>연결된 근거 후기가 없습니다.</p></c:if>
        <c:forEach var="source" items="${sources}"><article class="AdminQuizSource">
            <h4>후기 #${source.originalReviewId} · <c:out value="${source.sourceAuthor}"/></h4>
            <p>현재 원본 상태: <c:choose><c:when test="${source.sourceStatus == 'APPROVED'}">통과</c:when><c:when test="${source.sourceStatus == 'REJECTED'}">반려</c:when><c:when test="${source.sourceStatus == 'DELETED'}">삭제됨</c:when><c:otherwise>대기</c:otherwise></c:choose></p>
            <p class="AdminReviewContent"><c:out value="${source.sourceContent}"/></p>
        </article></c:forEach>
        <p class="AdminReviewMeta">근거 내용은 후보 등록 시점의 후기입니다.</p>
    </section>
                            <form method="post" class="AdminReviewForm" action="${pageContext.request.contextPath}/admin/quizzes/${quiz.candidateId}">
                                <input type="hidden" name="page" value="${page}"/>
                                <input type="hidden" name="version" value="${quiz.version}"/>
                                <input type="hidden" name="csrf" value="${sessionScope.adminQuizCsrf}"/>
                                <input type="hidden" name="status" value="${status}"/>
                                <input type="hidden" name="sort" value="${sort}"/>
                                <input type="hidden" name="query" value="<c:out value='${query}'/>"/>
                                <label for="reason-${quiz.candidateId}">반려 사유</label>
                                <textarea id="reason-${quiz.candidateId}" name="reason" maxlength="500" rows="3" required placeholder="반려 시 사유를 입력하세요"><c:out value="${errorCandidateId == quiz.candidateId ? errorReason : quiz.rejectionReason}"/></textarea>
                                <div class="AdminActions">
                                    <button type="submit" name="approved" value="1" formnovalidate class="AdminApprove" ${quiz.status == 'APPROVED' ? 'disabled' : ''}>통과</button>
                                    <button type="submit" name="approved" value="0" class="AdminReject" ${quiz.status == 'REJECTED' ? 'disabled' : ''}>반려</button>
                                </div>
                            </form>
</div>
<%@ include file="common/IncludeBottom.jsp" %>
