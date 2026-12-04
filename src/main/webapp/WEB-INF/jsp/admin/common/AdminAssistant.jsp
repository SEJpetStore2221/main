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
<%@ taglib uri="http://java.sun.com/jsp/jstl/core" prefix="c" %>
<%-- 관리자 AI 챗봇 패널 (재고 현황, 발주 추천, 판매 순위 질문). 동작은 js/admin-assistant.js, API 는 AdminAssistantController --%>
<%-- data-user: 대화 기록은 로그인한 관리자 계정별로 따로 보관한다 (다른 관리자로 로그인하면 이전 대화를 지운다) --%>
<link rel="stylesheet" href="${pageContext.request.contextPath}/css/admin-assistant.css?v=${applicationScope.assetVersion}"/>
<div id="admin-assistant" data-context-path="${pageContext.request.contextPath}" data-user="<c:out value='${sessionScope.accountBean.account.username}'/>">
    <section class="aa-panel" id="admin-assistant-panel" aria-label="관리자 AI 챗봇" hidden>
        <header class="aa-header">
            <strong>관리자 AI 챗봇</strong>
            <span>재고·발주·판매 현황을 물어보세요</span>
            <button type="button" class="aa-close" aria-label="관리자 AI 챗봇 닫기">×</button>
        </header>
        <div class="aa-log" role="log" aria-live="polite"></div>
        <div class="aa-suggestions">
            <button type="button">지금 주문해야 하는 재고 알려줘</button>
            <button type="button">재고 현황 요약해줘</button>
            <button type="button">최근 7일 많이 팔린 상품은?</button>
            <button type="button">금붕어 재고 몇 개 남았어?</button>
        </div>
        <form class="aa-form">
            <label class="aa-sr" for="admin-assistant-input">질문</label>
            <input id="admin-assistant-input" type="text" maxlength="500" autocomplete="off" placeholder="예: 불독 재고 얼마나 남았어?"/>
            <button type="submit">보내기</button>
        </form>
    </section>
    <button type="button" class="aa-toggle" aria-controls="admin-assistant-panel" aria-expanded="false">관리자 AI 챗봇</button>
</div>
<script src="${pageContext.request.contextPath}/js/admin-assistant.js?v=${applicationScope.assetVersion}" charset="UTF-8"></script>
