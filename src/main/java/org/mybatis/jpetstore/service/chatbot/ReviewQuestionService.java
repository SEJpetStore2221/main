/*
 *    Copyright 2010-2026 the original author or authors.
 *
 *    Licensed under the Apache License, Version 2.0 (the "License");
 *    you may not use this file except in compliance with the License.
 *    You may obtain a copy of the License at
 *
 *       https://www.apache.org/licenses/LICENSE-2.0
 *
 *    Unless required by applicable law or agreed to in writing, software
 *    distributed under the License is distributed on an "AS IS" BASIS,
 *    WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *    See the License for the specific language governing permissions and
 *    limitations under the License.
 */
package org.mybatis.jpetstore.service.chatbot;

import org.springframework.stereotype.Service;

/**
 * [구매자 후기 질문] 기능 자리. 챗봇의 "구매자 후기 Q&amp;A" 탭과 /chatbot/review 가 이 서비스를 호출한다.
 * <p>
 * TODO 구현 아이디어:
 * <ul>
 * <li>후기 저장 시 내용을 {@link EmbeddingClient} 로 임베딩해 product_review.embedding 에 저장 (03-chatbot-schema.sql)</li>
 * <li>질문(+선택한 상품 ID)을 임베딩 → 비슷한 후기 top-k 검색 → 후기 근거와 함께 답변</li>
 * </ul>
 */
@Service
public class ReviewQuestionService {

  public ChatReply ask(String productId, String question) {
    return ChatReply.comingSoon("구매자 후기 질문 기능은 준비 중이에요. 곧 실제 구매자 후기를 근거로 답해드릴게요!");
  }

}
