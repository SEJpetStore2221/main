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

import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;

/**
 * 챗봇에서 "퀴즈"를 물으면 안내하는 곳. 실제 퀴즈는 팀원이 만든 /quiz (QuizController) 에 있다: 장바구니에 담은 동물마다 3문제씩 나오고, 통과해야 결제할 수 있다.
 */
@Service
public class AdoptionQuizService {

  static final String QUIZ_GUIDE = "장바구니에 담고 결제 시 동물별 3문제 퀴즈가 나와요!";

  public ChatReply start() {
    return guide();
  }

  public ChatReply submit(Map<String, Object> answers) {
    return guide();
  }

  private static ChatReply guide() {
    return new ChatReply("ok", QUIZ_GUIDE, null, null, List.of(new ChatLink("퀴즈 풀러 가기 →", "/quiz")));
  }

}
