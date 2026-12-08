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

<style>
    #AccountLayout { display: flex; justify-content: center; align-items: flex-start; gap: 4ex; flex-wrap: wrap; }
    #PurchasedAnimals { width: 300px; text-align: left; margin-top: 2ex; }
    #PurchasedAnimals h3 { text-align: center; }
    #PurchasedAnimals .Empty { color: #666; text-align: center; }
    #PurchasedAnimals .Animal { border: 1px solid #ccc; background: #f7f7f7; padding: 1ex 1.5ex; margin: 0 0 1.2ex; }
    #PurchasedAnimals .AnimalName { font-weight: bold; font-size: 2ex; }
    #PurchasedAnimals .AnimalMeta { color: #666; font-size: 1.6ex; margin: .3ex 0 .8ex; }
    #PurchasedAnimals .QuizSummary { font-size: 1.7ex; margin-bottom: .5ex; }
    #PurchasedAnimals .QuizLink { color: #005e21; font-weight: bold; }
    #PurchasedAnimals .NoQuiz { color: #999; font-size: 1.6ex; }
</style>

<div id="Catalog">
<div id="AccountLayout">
<div id="AccountForm">
    <form method="post" action="${pageContext.request.contextPath}/account/edit">
        <input type="hidden" name="csrf" value="${sessionScope.accountEditCsrf}" />
        <input type="hidden" name="username" value="${account.username}" />

        <h3>User Information</h3>

        <table>
            <tr>
                <td>User ID:</td>
                <td>${account.username}</td>
            </tr>
            <tr>
                <td>New password:</td>
                <td><input type="password" name="password" /></td>
            </tr>
            <tr>
                <td>Repeat password:</td>
                <td><input type="password" name="repeatedPassword" /></td>
            </tr>
        </table>

        <%@ include file="IncludeAccountFields.jsp"%>

        <input type="submit" name="editAccount" value="Save Account Information" />

    </form>

    <a href="${pageContext.request.contextPath}/order/list">My Orders</a>
</div>

<div id="PurchasedAnimals">
    <h3>퀴즈 기록</h3>
    <c:choose>
        <c:when test="${empty purchasedAnimals}">
            <p class="Empty">아직 구매한 동물이 없어요.</p>
        </c:when>
        <c:otherwise>
            <c:forEach var="animal" items="${purchasedAnimals}">
                <div class="Animal">
                    <div class="AnimalName">
                        <a href="${pageContext.request.contextPath}/catalog/viewProduct?productId=${animal.productId}"><c:out value="${animal.productName}" /></a>
                        × ${animal.quantity}
                    </div>
                    <div class="AnimalMeta">
                        주문 #${animal.orderId} · <fmt:formatDate value="${animal.orderDate}" pattern="yyyy/MM/dd" />
                    </div>
                    <c:choose>
                        <c:when test="${animal.quizTaken}">
                            <div class="QuizSummary">퀴즈: ${animal.quizCount}문제 중 ${animal.firstTryCount}문제를 한 번에 맞췄어요.</div>
                            <a class="QuizLink" href="${pageContext.request.contextPath}/quiz/result?orderId=${animal.orderId}&amp;productId=${animal.productId}">퀴즈 결과 보기 ›</a>
                        </c:when>
                        <c:otherwise>
                            <span class="NoQuiz">퀴즈 기록 없음</span>
                        </c:otherwise>
                    </c:choose>
                </div>
            </c:forEach>
        </c:otherwise>
    </c:choose>
</div>
    <div id="PurchasedAnimals" class="MyReviews">
        <h3>내 후기</h3>
        <c:choose>
            <c:when test="${empty reviewProducts}">
                <p class="Empty">동물을 구매하면 후기를 쓸 수 있어요.</p>
            </c:when>
            <c:otherwise>
                <c:forEach var="animal" items="${reviewProducts}">
                    <c:set var="mine" value="${myReviews[animal.productId]}" />
                    <div class="Animal">
                        <div class="AnimalName"><c:out value="${animal.productName}" /></div>
                        <c:choose>
                            <c:when test="${mine != null}">
                                <div class="QuizSummary"><c:forEach begin="1" end="${mine.star}">★</c:forEach> <c:out value="${mine.content}" /></div>
                                <span class="NoQuiz">${mine.createdAt.toLocalDate()} 작성</span>
                            </c:when>
                            <c:otherwise>
                                <a class="QuizLink" href="${pageContext.request.contextPath}/catalog/viewProduct?productId=${animal.productId}#review-form">후기 쓰기 ›</a>
                            </c:otherwise>
                        </c:choose>
                    </div>
                </c:forEach>
            </c:otherwise>
        </c:choose>
    </div>
</div>
</div>

<%@ include file="../common/IncludeBottom.jsp"%>
