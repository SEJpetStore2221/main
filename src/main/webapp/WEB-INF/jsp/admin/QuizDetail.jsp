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
        <dt>출제 연결</dt><dd><c:choose>
            <c:when test="${empty quiz.publishedQuizId}">연결 없음</c:when>
            <c:when test="${quiz.publicationCurrent}">출제 문제 #${quiz.publishedQuizId} 연결됨</c:when>
            <c:otherwise>출제 문제 #${quiz.publishedQuizId} · 검수 또는 문제 내용 변경으로 재연동 확인 필요</c:otherwise>
        </c:choose></dd>
    </dl>
    <c:if test="${sourceWarningCount > 0}">
        <div id="source-warning" class="AdminSourceWarning" role="status">
            <strong>근거 후기 ${sourceWarningCount}건의 현재 상태가 변경되었습니다.</strong>
            <p>반려·삭제되었거나 대기 상태인 근거가 있습니다. 아래의 원본 상태와 등록 당시 내용을 확인한 뒤 판단하세요.</p>
        </div>
    </c:if>
                            <form method="post" class="AdminReviewForm AdminQuizModerationForm" action="${pageContext.request.contextPath}/admin/quizzes/${quiz.candidateId}">
                                <input type="hidden" name="page" value="${page}"/>
                                <input type="hidden" name="version" value="${quiz.version}"/>
                                <input type="hidden" name="csrf" value="${sessionScope.adminQuizCsrf}"/>
                                <input type="hidden" name="status" value="${status}"/>
                                <input type="hidden" name="sort" value="${sort}"/>
                                <input type="hidden" name="query" value="<c:out value='${query}'/>"/>
                                <label for="reason-${quiz.candidateId}">반려 사유</label>
                                <textarea id="reason-${quiz.candidateId}" name="reason" maxlength="500" rows="2" required placeholder="반려 시 사유를 입력하세요"><c:out value="${errorCandidateId == quiz.candidateId ? errorReason : quiz.rejectionReason}"/></textarea>
                                <div class="AdminActions">
                                    <button type="submit" name="approved" value="1" formnovalidate class="AdminApprove" ${quiz.status == 'APPROVED' and not quiz.productChanged ? 'disabled' : ''}>통과</button>
                                    <button type="submit" name="approved" value="0" class="AdminReject" ${quiz.status == 'REJECTED' ? 'disabled' : ''}>반려</button>
                                </div>
                            </form>
    <c:if test="${quiz.productChanged}"><div class="AdminSourceWarning" role="status"><strong>상품 정보가 변경되어 재검수가 필요합니다.</strong><p>기존 승인만으로는 출제되지 않습니다. 현재 상품 설명과 문제를 대조한 뒤 다시 통과 처리하세요.</p><p class="AdminReviewContent"><c:out value="${quiz.currentProductDescription}"/></p></div></c:if>
    <section class="AdminReviewBody">
        <h3>문제</h3><p class="AdminReviewContent"><c:out value="${quiz.question}"/></p>
        <ol class="AdminQuizChoices"><c:forEach var="choice" items="${quiz.choices}" varStatus="item"><li class="${item.count == quiz.answer ? 'correct' : ''}"><c:out value="${choice}"/><c:if test="${item.count == quiz.answer}"> <strong>(정답)</strong></c:if></li></c:forEach></ol>
        <h3>해설</h3><p class="AdminReviewContent"><c:out value="${quiz.explanation}"/></p>
    </section>
    <section class="AdminReviewBody"><h3>생성에 사용한 근거 후기 (${sources.size()}건)</h3>
        <c:if test="${empty sources}"><p>연결된 근거 후기가 없습니다.</p></c:if>
        <c:forEach var="source" items="${sources}" varStatus="sourceIndex">
            <details class="AdminQuizSource" ${sourceIndex.first || source.changed ? 'open' : ''}>
                <summary>후기 #${source.originalReviewId} · <c:out value="${source.sourceAuthor}"/>
                    <span class="${source.changed ? 'AdminSourceChanged' : ''}">
                        <c:choose><c:when test="${source.sourceStatus == 'APPROVED'}">통과</c:when><c:when test="${source.sourceStatus == 'REJECTED'}">반려</c:when><c:when test="${source.sourceStatus == 'DELETED'}">삭제됨</c:when><c:when test="${source.sourceStatus == 'CHANGED'}">내용 변경</c:when><c:otherwise>대기</c:otherwise></c:choose>
                    </span>
                </summary>
                <c:if test="${not empty source.sourceCreatedAt}"><p class="AdminReviewMeta">후기 작성일: <c:out value="${source.sourceCreatedAt.toLocalDate()}"/> <c:out value="${source.sourceCreatedAt.toLocalTime().withNano(0)}"/></p></c:if>
                <c:if test="${not empty source.reviewId}">
                    <c:url var="originalUrl" value="/admin/reviews/${source.reviewId}"><c:param name="status" value="${source.sourceStatus}"/></c:url>
                    <a href="<c:out value='${originalUrl}'/>" target="_blank" rel="noopener noreferrer">원본 후기 확인 (새 창)</a>
                </c:if>
                <p class="AdminReviewContent"><c:out value="${source.sourceContent}"/></p>
            </details>
        </c:forEach>
        <p class="AdminReviewMeta">근거 내용은 후보 등록 시점의 후기입니다.</p>
    </section>

</div>
<%@ include file="common/IncludeBottom.jsp" %>
