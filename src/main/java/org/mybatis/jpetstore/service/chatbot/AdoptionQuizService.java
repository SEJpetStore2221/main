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

import org.mybatis.jpetstore.domain.Account;
import org.springframework.stereotype.Service;

/**
 * 챗봇에서 "퀴즈"를 물으면 안내하는 곳. 실제 퀴즈는 팀원이 만든 /quiz (QuizController) 에 있다: 장바구니에 담은 동물마다 3~4문제씩(기본 3문제 + 후기 기반 문제 최대 1개) 나오고,
 * 통과해야 결제할 수 있다.
 * <p>
 * 결제(주문)는 로그인해야 할 수 있으므로, 로그인 전에는 로그인부터 안내하고 로그인 링크를 준다. 로그인 후에는 퀴즈 안내와 퀴즈 링크를 준다.
 */
@Service
public class AdoptionQuizService {

  /**
   * @param account
   *          로그인한 사용자 (로그인하지 않았으면 null)
   */
  public ChatReply start(Account account) {
    return guide(account);
  }

  public ChatReply submit(Map<String, Object> answers, Account account) {
    return guide(account);
  }

  private static ChatReply guide(Account account) {
    if (account == null) {
      return new ChatReply("ok", ChatbotMessages.QUIZ_GUIDE_BEFORE_LOGIN, null, null,
          List.of(new ChatLink(ChatbotMessages.LINK_LOGIN, "/account")));
    }
    return new ChatReply("ok", ChatbotMessages.QUIZ_GUIDE, null, null,
        List.of(new ChatLink(ChatbotMessages.LINK_QUIZ, "/quiz")));
  }

}
