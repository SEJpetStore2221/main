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
<%@ page pageEncoding="UTF-8"%>
<%@ include file="../common/IncludeTop.jsp"%>

<div id="BackLink"><a href="${pageContext.request.contextPath}/catalog/viewCategory?categoryId=${product.categoryId}">Return to ${product.categoryId}</a></div>

<div id="Catalog">

    <h2><c:out value="${product.name}" /></h2>

    <c:if test="${not product.active}"><p>현재 판매 중지된 상품입니다.</p></c:if>
    <table>
        <tr>
            <th>Item ID</th>
            <th>Product ID</th>
            <th>Description</th>
            <th>List Price</th>
            <th>&nbsp;</th>
        </tr>
        <c:forEach var="item" items="${itemList}">
            <tr>
                <td><a href="${pageContext.request.contextPath}/catalog/viewItem?itemId=${item.itemId}">${item.itemId}</a></td>
                <td>${item.product.productId}</td>
                <td><c:out value="${item.attribute1} ${item.attribute2} ${item.attribute3} ${item.attribute4} ${item.attribute5} ${product.name}" /></td>
                <td><fmt:formatNumber value="${item.listPrice}" pattern="$#,##0.00" /></td>
                <td><a class="Button" href="${pageContext.request.contextPath}/cart/addItem?workingItemId=${item.itemId}">Add to Cart</a></td>
            </tr>
        </c:forEach>
        <tr>
            <td>
            </td>
        </tr>
    </table>

    <h3>리뷰</h3>
    <c:if test="${averageStar != null}">
        <p>평균 별점: <fmt:formatNumber value="${averageStar}" pattern="0.0" /> / 5</p>
    </c:if>

    <c:choose>
        <c:when test="${empty reviewList}">
            <p>아직 리뷰가 없습니다.</p>
        </c:when>
        <c:otherwise>
            <table>
                <tr><th>작성자</th><th>별점</th><th>내용</th><th>작성일</th><th>&nbsp;</th></tr>
                <c:forEach var="review" items="${reviewList}">
                    <tr>
                        <td><c:out value="${review.userId}" /></td>
                        <td><c:forEach begin="1" end="${review.star}">★</c:forEach></td>
                        <td><c:out value="${review.content}" /></td>
                        <td>${review.createdAt.toLocalDate()}</td>
                        <td>
                            <c:if test="${sessionScope.accountBean.authenticated
                                         and sessionScope.accountBean.account.username == review.userId}">
                                <form method="post" action="${pageContext.request.contextPath}/review/delete">
                                    <input type="hidden" name="csrf" value="${sessionScope.reviewCsrf}" />
                                    <input type="hidden" name="reviewId" value="${review.reviewId}" />
                                    <input type="hidden" name="productId" value="${product.productId}" />
                                    <button type="submit">삭제</button>
                                </form>
                            </c:if>
                        </td>
                    </tr>
                </c:forEach>
            </table>
        </c:otherwise>
    </c:choose>

    <h3 id="review-form">리뷰 쓰기</h3>
    <c:choose>
        <c:when test="${reviewWriteState == 'CAN_WRITE'}">
            <form method="post" action="${pageContext.request.contextPath}/review/add">
                <input type="hidden" name="csrf" value="${sessionScope.reviewCsrf}" />
                <input type="hidden" name="productId" value="${product.productId}" />
                별점:
                <select name="star">
                    <option value="5">★★★★★</option>
                    <option value="4">★★★★</option>
                    <option value="3">★★★</option>
                    <option value="2">★★</option>
                    <option value="1">★</option>
                </select>
                <br />
                <textarea name="content" rows="3" cols="60" maxlength="255" required></textarea>
                <br />
                <button type="submit">리뷰 등록</button>
            </form>
        </c:when>
        <c:when test="${reviewWriteState == 'ALREADY_REVIEWED'}">
            <p>이미 이 상품에 리뷰를 작성했어요. 다시 쓰려면 위 목록에서 내 리뷰를 삭제한 뒤 작성해 주세요.</p>
        </c:when>
        <c:when test="${reviewWriteState == 'NOT_PURCHASED'}">
            <p>이 동물을 구매한 회원만 리뷰를 쓸 수 있어요. 구매한 뒤 이 화면에서 리뷰를 남겨 주세요.</p>
        </c:when>
        <c:otherwise>
            <p><a href="${pageContext.request.contextPath}/account">로그인</a>하고 이 동물을 구매하면 리뷰를 쓸 수 있어요.</p>
        </c:otherwise>
    </c:choose>

</div>

<%@ include file="../common/IncludeBottom.jsp"%>
