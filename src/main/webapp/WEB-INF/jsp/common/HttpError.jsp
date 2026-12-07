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
<%--
  web.xml 의 <error-page> 가 400/403/404/405/500 과 처리되지 않은 예외를 이 화면으로 보낸다.
  Tomcat 기본 오류 화면 대신 보여 주어 서버 종류·버전, 예외 내용, 스택 추적이 밖으로 보이지 않게 한다.
  예외나 요청 정보는 화면에 출력하지 않는다. 세션·DB 에 기대지 않도록 공통 상단(IncludeTop)은 쓰지 않는다.
--%>
<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" language="java" isErrorPage="true" session="false"%>
<%@ taglib uri="http://java.sun.com/jsp/jstl/core" prefix="c"%>
<c:set var="status" value="${requestScope['javax.servlet.error.status_code']}" />
<c:choose>
    <c:when test="${status == 400}">
        <c:set var="title" value="잘못된 요청입니다" />
        <c:set var="detail" value="주소나 입력한 값이 올바르지 않아요. 주소를 다시 확인해 주세요." />
    </c:when>
    <c:when test="${status == 403}">
        <c:set var="title" value="접근할 수 없는 페이지입니다" />
        <c:set var="detail" value="이 페이지를 볼 수 있는 권한이 없어요." />
    </c:when>
    <c:when test="${status == 404}">
        <c:set var="title" value="페이지를 찾을 수 없습니다" />
        <c:set var="detail" value="주소가 바뀌었거나 없는 페이지예요." />
    </c:when>
    <c:when test="${status == 405}">
        <c:set var="title" value="지원하지 않는 요청입니다" />
        <c:set var="detail" value="이 주소는 이런 방식으로 열 수 없어요." />
    </c:when>
    <c:otherwise>
        <c:set var="status" value="500" />
        <c:set var="title" value="일시적인 오류가 발생했습니다" />
        <c:set var="detail" value="잠시 후 다시 시도해 주세요. 문제가 계속되면 고객센터로 문의해 주세요." />
    </c:otherwise>
</c:choose>
<!DOCTYPE html>
<html lang="ko">
<head>
    <meta charset="UTF-8" />
    <meta name="viewport" content="width=device-width, initial-scale=1" />
    <meta name="robots" content="noindex" />
    <title>JPetStore - <c:out value="${title}" /></title>
    <%-- 사이트 CSS(jpetstore.css)의 전역 body/div 규칙과 섞이지 않도록 이 화면만의 스타일을 쓴다 --%>
    <style>
        html, body { margin: 0; padding: 0; background: #f5f5f0; color: #333;
            font-family: -apple-system, BlinkMacSystemFont, "Apple SD Gothic Neo", "Malgun Gothic", sans-serif; }
        .http-error { box-sizing: border-box; width: 100%; max-width: 520px; margin: 80px auto; padding: 32px 24px;
            text-align: center; background: #fff; border-radius: 12px; box-shadow: 0 2px 12px rgba(0, 0, 0, .08); }
        .http-error .code { font-size: 56px; font-weight: bold; color: #4a7c3a; margin: 0; }
        .http-error h1 { font-size: 22px; margin: 12px 0 8px; word-break: keep-all; }
        .http-error p { color: #555; margin: 0 0 24px; word-break: keep-all; }
        .http-error a { display: inline-block; padding: 10px 20px; border-radius: 6px; background: #4a7c3a; color: #fff; text-decoration: none; }
    </style>
</head>
<body>
    <div class="http-error">
        <p class="code"><c:out value="${status}" /></p>
        <h1><c:out value="${title}" /></h1>
        <p><c:out value="${detail}" /></p>
        <a href="${pageContext.request.contextPath}/">홈으로 가기</a>
    </div>
</body>
</html>
