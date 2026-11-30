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

import java.util.Map;

import org.springframework.stereotype.Service;

/**
 * [입양 전 퀴즈] 기능 자리. 챗봇의 "입양 전 퀴즈" 탭과 /chatbot/quiz 가 이 서비스를 호출한다.
 * <p>
 * TODO 구현 아이디어:
 * <ul>
 * <li>start(): 질문 목록(주거 형태, 하루 돌봄 가능 시간, 알레르기, 예산 등) 반환</li>
 * <li>submit(answers): 점수/조건으로 입양 준비도 판정 + 어울리는 동물을 {@link ChatbotService} 벡터 검색으로 추천</li>
 * </ul>
 */
@Service
public class AdoptionQuizService {

  public ChatReply start() {
    return ChatReply.comingSoon("입양 전 퀴즈는 준비 중이에요. 곧 생활 환경에 맞는 반려동물을 찾아드릴게요!");
  }

  public ChatReply submit(Map<String, Object> answers) {
    return ChatReply.comingSoon("입양 전 퀴즈 채점 기능은 준비 중이에요.");
  }

}
