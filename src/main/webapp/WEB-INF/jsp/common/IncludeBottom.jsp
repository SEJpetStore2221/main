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
</div>

<div id="Footer">

<div id="PoweredBy">&nbsp;<a href="http://www.mybatis.org">www.mybatis.org</a>
</div>

<div id="Banner"><c:if test="${sessionScope.accountBean != null }">
	<c:if test="${sessionScope.accountBean.authenticated}">
		<c:if test="${sessionScope.accountBean.account.bannerOption}">
          ${sessionScope.accountBean.account.bannerName}
        </c:if>
	</c:if>
</c:if></div>

</div>

<%-- AI 챗봇 위젯 (상품 상담 / 퀴즈 안내 / 구매자 후기 Q&A / 키우는 법·먹이·특징·병) --%>
<%-- Pretendard: Korean-readable web font for the chatbot (falls back to system Korean fonts) --%>
<link rel="stylesheet" href="https://cdn.jsdelivr.net/gh/orioncactus/pretendard@v1.3.9/dist/web/variable/pretendardvariable-dynamic-subset.min.css" />
<%-- ?v= : deploy-time version so browsers don't keep a stale cached copy (see AssetVersionListener) --%>
<link rel="stylesheet" href="${pageContext.request.contextPath}/css/chatbot.css?v=${applicationScope.assetVersion}" type="text/css" />
<script id="jps-chatbot-script" src="${pageContext.request.contextPath}/js/chatbot.js?v=${applicationScope.assetVersion}" charset="UTF-8"
        data-context-path="${pageContext.request.contextPath}"
        data-user="<c:if test='${sessionScope.accountBean != null && sessionScope.accountBean.authenticated}'><c:out value='${sessionScope.accountBean.account.username}'/></c:if>"></script>

</body>
</html>
