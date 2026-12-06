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
<%@ taglib uri="http://java.sun.com/jsp/jstl/functions" prefix="fn"%>

<style>
    #QuizResult { max-width: 720px; margin: 0 auto; text-align: left; }
    #QuizResult h2 { text-align: center; }
    #QuizResult .Summary { text-align: center; font-weight: bold; color: #005e21; }
    #QuizResult .QuizCard { border: 1px solid #ccc; background: #f7f7f7; padding: 1.5ex 2ex; margin: 2ex 0; }
    #QuizResult .QuizCard.FirstTry { border-color: #54c07a; }
    #QuizResult .QuizMeta { font-size: 1.6ex; color: #666; }
    #QuizResult .QuizMeta .Badge { font-weight: bold; color: #005e21; }
    #QuizResult .QuizMeta .Badge.Retry { color: #b00; }
    #QuizResult .QuizQuestion { font-size: 2.2ex; font-weight: bold; margin: 1ex 0 1.5ex; }
    #QuizResult .QuizChoice { margin: .8ex 0; padding: 1ex 1.5ex; font-size: 1.9ex; background: #fff; border: 1px solid #999; }
    #QuizResult .QuizChoice.Wrong { color: #b00; background: #f3e6e6; border-color: #dbb; text-decoration: line-through; }
    #QuizResult .QuizChoice.Correct { color: #fff; background: #005e21; border-color: #005e21; font-weight: bold; }
    #QuizResult .QuizMark { display: inline-block; width: 2.5ex; font-weight: bold; }
    #QuizResult .QuizExplanation { margin: 1.5ex 0 0; padding: 1ex 1.5ex; background: #e6f5eb; border-left: 4px solid #005e21; line-height: 1.6; }
</style>

<div id="BackLink"><a href="${pageContext.request.contextPath}/account/edit">Return to My Account</a></div>

<div id="Catalog">
    <div id="QuizResult">

        <h2>구매 전 퀴즈 결과</h2>
        <p class="Summary">
            <c:out value="${productName}" /> · 주문 #${orderId} ·
            ${fn:length(quizResults)}문제 중 ${firstTryCount}문제를 한 번에 맞췄어요.
        </p>

        <c:forEach var="result" items="${quizResults}" varStatus="status">
            <div class="QuizCard${result.firstTry ? ' FirstTry' : ''}">
                <div class="QuizMeta">
                    문제 ${status.count} ·
                    <c:choose>
                        <c:when test="${result.firstTry}"><span class="Badge"> 정답</span></c:when>
                        <c:otherwise><span class="Badge Retry">오답 ${result.wrongCount}번 후 정답</span></c:otherwise>
                    </c:choose>
                </div>
                <p class="QuizQuestion"><c:out value="${result.question}" /></p>

                <c:forEach var="choice" items="${result.choiceResults}">
                    <c:choose>
                        <c:when test="${choice.status == 'CORRECT'}">
                            <div class="QuizChoice Correct"><span class="QuizMark">✓</span><c:out value="${choice.text}" /></div>
                        </c:when>
                        <c:when test="${choice.status == 'WRONG'}">
                            <div class="QuizChoice Wrong"><span class="QuizMark">✕</span><c:out value="${choice.text}" /></div>
                        </c:when>
                        <c:otherwise>
                            <div class="QuizChoice"><span class="QuizMark">${choice.number}.</span><c:out value="${choice.text}" /></div>
                        </c:otherwise>
                    </c:choose>
                </c:forEach>

                <div class="QuizExplanation"><c:out value="${result.explanation}" /></div>
            </div>
        </c:forEach>

    </div>
</div>

<%@ include file="../common/IncludeBottom.jsp"%>
