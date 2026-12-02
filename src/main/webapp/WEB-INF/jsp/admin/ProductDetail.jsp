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
<c:url var="back" value="/admin/products"><c:param name="status" value="${status}"/><c:param name="query" value="${query}"/><c:param name="sort" value="${sort}"/><c:param name="category" value="${category}"/><c:param name="page" value="${page}"/></c:url><a href="${back}">← 상품 목록</a>
<h1>${newProduct ? '상품 등록' : '상품 상세·수정'} <c:if test="${not newProduct}">· <c:out value="${product.productId}"/></c:if></h1>
<c:if test="${not empty catalogMessage}"><div role="status" class="OperationNotice"><c:out value="${catalogMessage}"/></div></c:if>
<c:if test="${not empty catalogError}"><div role="alert" class="OperationError"><c:out value="${catalogError}"/></div></c:if>
<c:set var="f" value="${errorKind == 'info' ? inputForm : product}"/>
<c:url var="save" value="/admin/products${newProduct ? '' : '/'.concat(product.productId)}"/>
<div class="OperationDetailGrid"><section class="OperationCard"><h2>기본 정보</h2>
<form method="post" action="${save}" class="OperationForm" onsubmit="if(this.checkValidity()){this.querySelector('button[type=submit]').disabled=true;}">
<input type="hidden" name="csrf" value="${sessionScope.adminCatalogCsrf}"/>
<input type="hidden" name="version" value="${product.version}"/>
<input type="hidden" name="status" value="<c:out value='${status}'/>"/><input type="hidden" name="query" value="<c:out value='${query}'/>"/><input type="hidden" name="sort" value="<c:out value='${sort}'/>"/><input type="hidden" name="filterCategory" value="<c:out value='${category}'/>"/><input type="hidden" name="page" value="${page}"/>

<c:if test="${newProduct}"><label for="product-id">상품 번호</label><input id="product-id" name="id" maxlength="10" pattern="[A-Z0-9][A-Z0-9_-]{0,9}" required value="<c:out value='${f.id}'/>"/><p class="OperationHelp">영문 대문자·숫자·하이픈·밑줄, 최대 10자. 등록 후 변경할 수 없습니다.</p></c:if>
<label for="product-name">상품명</label><input id="product-name" name="name" maxlength="80" required value="<c:out value='${f.name}'/>"/>
<label for="product-category">카테고리</label><select id="product-category" name="category" required><option value="">선택하세요</option><c:forEach var="cat" items="${categories}"><option value="<c:out value='${cat.id}'/>" ${f.category == cat.id ? 'selected' : ''}><c:out value="${cat.name}"/></option></c:forEach></select>
<label for="product-active">판매 상태</label><select id="product-active" name="active"><option value="true" ${f.active == true ? 'selected' : ''}>판매 중</option><option value="false" ${f.active == false ? 'selected' : ''}>판매 중지</option></select>
<c:if test="${not newProduct}"><div class="OperationNotice"><p>기본 퀴즈: ${product.baseQuizCount}개 / 판매 시작에 최소 3개 필요</p><c:if test="${product.baseQuizCount < 3}"><p>퀴즈 담당자가 기본 문제를 준비한 뒤 판매를 시작할 수 있습니다.</p></c:if><c:if test="${product.quizReviewRequired}"><p>상품 설명 또는 카테고리가 변경되어 판매가 중지되었습니다. 기본 퀴즈가 현재 상품에 맞는지 확인하세요.</p><label><input type="checkbox" name="baseReviewed" value="true"/> 기본 퀴즈 내용을 현재 상품과 대조했습니다.</label></c:if></div></c:if>
<p class="OperationHelp">설명이나 카테고리를 바꾸면 퀴즈 확인을 위해 판매가 일시 중지됩니다.</p>
<p class="OperationHelp">판매 중지 상품은 상품 목록과 추천에서 제외되며 새 주문을 할 수 없습니다.</p>
<label for="product-description">설명</label><textarea id="product-description" name="description" maxlength="255" rows="5"><c:out value="${f.description}"/></textarea>
<c:if test="${newProduct}"><h2>첫 옵션</h2><label for="first-item">옵션 번호</label><input id="first-item" name="itemId" maxlength="10" pattern="[A-Z0-9][A-Z0-9_-]{0,9}" required value="<c:out value='${f.itemId}'/>"/>
<label for="first-label">옵션명</label><input id="first-label" name="label" maxlength="80" required value="<c:out value='${f.label}'/>"/>
<label for="first-price">판매 가격 ($)</label><input id="first-price" name="price" type="number" min="0" max="99999999.99" step="0.01" required value="<c:out value='${f.price}'/>"/>
<label for="first-qty">초기 재고</label><input id="first-qty" name="qty" type="number" min="0" max="1000000" step="1" required value="<c:out value='${not empty f.qty ? f.qty : 0}'/>"/>
</c:if>
<label for="product-reason">변경 사유</label><textarea id="product-reason" name="reason" maxlength="500" rows="3" required><c:out value="${errorKind == 'info' ? inputForm.reason : ''}"/></textarea><button type="submit" class="OperationPrimary">${newProduct ? '상품과 첫 옵션 등록' : '상품 정보 저장'}</button>
</form></section><aside class="OperationCard OperationEdit"><h2>관리 안내</h2><p>상품 번호와 옵션 번호는 등록 후 유지됩니다.</p><c:if test="${newProduct}"><p>신규 상품은 판매 중지로 등록한 뒤, 구매 전 퀴즈 준비를 확인하고 판매를 시작하세요.</p></c:if><p>재고 변경은 재고 관리에서 처리하며, 기존 주문의 구매 가격은 상품 가격을 바꿔도 유지됩니다.</p><p>판매 중지와 재개는 기본 정보의 판매 상태를 변경해 저장하세요.</p><c:if test="${not newProduct}"><c:url var="stockLink" value="/admin/inventory"><c:param name="query" value="${product.productId}"/></c:url><a href="${stockLink}">이 상품 재고 관리 →</a></c:if></aside></div>
<c:if test="${not newProduct}"><h2>판매 옵션</h2>
<div class="CatalogOptionGrid"><c:forEach var="o" items="${options}"><section class="OperationCard"><h3><c:out value="${o.itemId}"/></h3><c:set var="f" value="${errorKind == o.itemId ? inputForm : o}"/>
<c:url var="optionSave" value="/admin/products/${product.productId}/options/${o.itemId}"/><form method="post" action="${optionSave}" class="OperationForm"><input type="hidden" name="csrf" value="${sessionScope.adminCatalogCsrf}"/>
<input type="hidden" name="version" value="${product.version}"/>
<input type="hidden" name="status" value="<c:out value='${status}'/>"/><input type="hidden" name="query" value="<c:out value='${query}'/>"/><input type="hidden" name="sort" value="<c:out value='${sort}'/>"/><input type="hidden" name="filterCategory" value="<c:out value='${category}'/>"/><input type="hidden" name="page" value="${page}"/>

<label>옵션명 <input name="label" maxlength="80" required value="<c:out value='${f.label}'/>"/></label><label>판매 가격 ($) <input name="price" type="number" min="0" max="99999999.99" step="0.01" required value="<c:out value='${f.price}'/>"/></label>
<p>현재 재고: ${o.qty}개</p><label>변경 사유 <textarea name="reason" maxlength="500" rows="2" required><c:out value="${errorKind == o.itemId ? inputForm.reason : ''}"/></textarea></label><button type="submit" class="OperationPrimary">옵션 저장</button></form></section></c:forEach></div>
<details class="OperationCard" ${errorKind == 'newOption' ? 'open' : ''}><summary>새 옵션 추가</summary><c:url var="newOption" value="/admin/products/${product.productId}/options"/>
<c:set var="f" value="${errorKind == 'newOption' ? inputForm : null}"/><form method="post" action="${newOption}" class="OperationForm"><input type="hidden" name="csrf" value="${sessionScope.adminCatalogCsrf}"/>
<input type="hidden" name="version" value="${product.version}"/>
<input type="hidden" name="status" value="<c:out value='${status}'/>"/><input type="hidden" name="query" value="<c:out value='${query}'/>"/><input type="hidden" name="sort" value="<c:out value='${sort}'/>"/><input type="hidden" name="filterCategory" value="<c:out value='${category}'/>"/><input type="hidden" name="page" value="${page}"/>

<label>옵션 번호 <input name="itemId" maxlength="10" pattern="[A-Z0-9][A-Z0-9_-]{0,9}" required value="<c:out value='${f.itemId}'/>"/></label><label>옵션명 <input name="label" maxlength="80" required value="<c:out value='${f.label}'/>"/></label><label>판매 가격 ($) <input name="price" type="number" min="0" max="99999999.99" step="0.01" required value="<c:out value='${f.price}'/>"/></label><label>초기 재고 <input name="qty" type="number" min="0" max="1000000" step="1" required value="<c:out value='${not empty f.qty ? f.qty : 0}'/>"/></label><label>변경 사유 <textarea name="reason" maxlength="500" rows="2" required><c:out value="${f.reason}"/></textarea></label><button type="submit" class="OperationPrimary">옵션 등록</button></form></details>
<section class="OperationCard"><h2>상품 변경 이력</h2><p class="OperationHelp">최근 100건</p><div class="OperationTableWrap"><table class="OperationTable"><thead><tr><th>변경일</th><th>관리자</th><th>작업</th><th>변경 내용</th><th>사유</th></tr></thead><tbody><c:forEach var="event" items="${history}"><tr><td><c:out value="${event.createdAt}"/></td><td><c:out value="${event.actor}"/></td><td><c:out value="${event.action}"/></td><td><c:out value="${event.detail}"/></td><td><c:out value="${event.reason}"/></td></tr></c:forEach><c:if test="${empty history}"><tr><td colspan="5">관리자 변경 이력이 없습니다.</td></tr></c:if></tbody></table></div></section>
</c:if></section><%@ include file="common/IncludeBottom.jsp" %>
